package com.example.esketit.service;

import static org.assertj.core.api.Assertions.*;

import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.entities.MessageEmbed.Field;

import com.example.esketit.common.constants.League;
import com.example.esketit.dto.MatchResponseDto.Match;
import com.example.esketit.dto.StandingResponseDto.StandingGroup.Table;
import com.example.esketit.dto.Team;

class BriefingFormatterTest {

	private static final Team ARS = team(57, "ARS", "Arsenal");
	private static final Team MCI = team(65, "MCI", "Man City");
	private static final Team LIV = team(64, "LIV", "Liverpool");
	private static final Team BRE = team(402, "BRE", "Brentford");
	private static final Team LEE = team(341, "LEE", "Leeds United");
	private static final Team SUN = team(71, "SUN", "Sunderland");

	/** 2026-12-02 19:30 UTC = 12월 3일(목) 새벽 4:30 KST */
	private static final ZonedDateTime AT_0430_KST = ZonedDateTime.parse("2026-12-02T19:30:00Z");
	private static final ZonedDateTime AT_0515_KST = ZonedDateTime.parse("2026-12-02T20:15:00Z");

	private final BriefingFormatter formatter = new BriefingFormatter();

	@Test
	@DisplayName("경기를 킥오프 시간대별로 묶고, 순위와 빅매치를 표시한다")
	void formatsBriefing() {
		List<Match> matches = List.of(
			match(BRE, ARS, AT_0515_KST),
			match(LIV, SUN, AT_0430_KST),
			match(MCI, LEE, AT_0430_KST));

		MessageEmbed embed = this.formatter.format(League.EPL, matches, standings(), Map.of(57L, "<:crest_57:1>"), true);

		assertThat(embed.getTitle()).isEqualTo("12월 3일(목) 새벽 EPL 브리핑");
		assertThat(embed.getAuthor().getName()).isEqualTo("Premier League · 13라운드");
		assertThat(embed.getAuthor().getIconUrl()).isEqualTo("attachment://emblem.png");
		assertThat(embed.getThumbnail().getUrl()).isEqualTo("attachment://emblem.png");
		assertThat(embed.getDescription()).isEqualTo("**3경기**가 열립니다. 첫 킥오프는 **새벽 4:30** (한국 시간)");

		List<Field> fields = embed.getFields();
		assertThat(fields.get(0).getName()).isEqualTo("새벽 4:30");
		assertThat(fields.get(0).getValue()).isEqualTo(
			"**Liverpool** (4위) vs **Sunderland** (18위)\n"
				+ "**Man City** (2위) vs **Leeds United** (7위) `빅매치`");
		assertThat(fields.get(1).getName()).isEqualTo("새벽 5:15");
		assertThat(fields.get(1).getValue())
			.isEqualTo("**Brentford** (6위) vs <:crest_57:1> **Arsenal** (1위) `빅매치`");
	}

	@Test
	@DisplayName("리그 요약 구간을 인라인 필드로 보여주고 전체 순위 링크를 붙인다")
	void summarizesStandings() {
		MessageEmbed embed = this.formatter.format(League.EPL, List.of(match(LIV, SUN, AT_0430_KST)), standings(), Map.of(), false);

		assertThat(embed.getFields())
			.filteredOn(Field::isInline)
			.extracting(Field::getName)
			.containsExactly("선두권", "유럽 대항전권", "강등권");
		assertThat(embed.getFields()).filteredOn(Field::isInline).first()
			.extracting(Field::getValue)
			.isEqualTo("1. ARS **29점**\n2. MCI **23점**\n3. T3 **22점**\n4. LIV **22점**");
		assertThat(embed.getFields().getLast().getValue()).isEqualTo("[전체 순위 보기](https://www.premierleague.com/tables)");
		assertThat(embed.getThumbnail()).isNull();
		assertThat(embed.getAuthor().getIconUrl()).isNull();
	}

	@Test
	@DisplayName("순위표가 없으면 순위 표기와 요약 없이 경기만 보여준다")
	void withoutStandings() {
		MessageEmbed embed = this.formatter.format(League.EPL, List.of(match(MCI, LEE, AT_0430_KST)), List.of(), Map.of(), false);

		assertThat(embed.getFields().getFirst().getValue()).isEqualTo("**Man City** vs **Leeds United**");
		assertThat(embed.getFields()).noneMatch(Field::isInline);
	}

	@Test
	@DisplayName("한 시간대 경기가 필드 값 제한(1024자)을 넘으면 이름 없는 필드로 이어 붙인다")
	void splitsLongField() {
		List<Match> matches = new ArrayList<>();
		for (int i = 0; i < 30; i++) {
			matches.add(match(team(2000 + i, "H" + i, "Home Team Number " + i), team(3000 + i, "A" + i, "Away Team Number " + i), AT_0430_KST));
		}

		MessageEmbed embed = this.formatter.format(League.LIGUE_1, matches, List.of(), Map.of(), false);

		List<Field> matchFields = embed.getFields().stream().filter(field -> !field.isInline()).toList();
		assertThat(matchFields).hasSizeGreaterThan(1);
		assertThat(matchFields.getFirst().getName()).isEqualTo("새벽 4:30");
		assertThat(matchFields.get(1).getName()).isEqualTo(EmbedBuilder.ZERO_WIDTH_SPACE);
		assertThat(matchFields).allSatisfy(field -> assertThat(field.getValue().length()).isLessThanOrEqualTo(1024));
		assertThat(String.join("\n", matchFields.stream().map(Field::getValue).toList()).lines()).hasSize(30);
	}

	@Test
	@DisplayName("경기가 없으면 IllegalArgumentException을 던진다")
	void rejectsEmptyMatches() {
		assertThatThrownBy(() -> this.formatter.format(League.EPL, List.of(), List.of(), Map.of(), false))
			.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	@DisplayName("엠블럼 대상 팀은 오늘 경기 팀과 순위 요약에 나오는 팀이다")
	void teamsShown() {
		assertThat(this.formatter.teamsShown(League.EPL, List.of(match(LIV, SUN, AT_0430_KST)), standings()))
			.extracting(Team::tla)
			.containsExactlyInAnyOrder("LIV", "SUN", "ARS", "MCI", "T3", "T5", "BRE", "LEE", "T19", "T20");
	}

	@Test
	@DisplayName("약칭(TLA)이 같아도 팀 id가 다르면 각자의 엠블럼 이모지와 순위를 받는다")
	void distinguishesTeamsBySameTla() {
		Team barcelona = team(81, "FCB", "Barça");
		Team bayern = team(5, "FCB", "Bayern");
		List<Table> table = List.of(
			new Table(1, bayern, 6, 6, 0, 0, 18),
			new Table(2, barcelona, 6, 5, 0, 1, 15));

		MessageEmbed embed = this.formatter.format(League.CHAMPIONS_LEAGUE, List.of(match(barcelona, bayern, AT_0430_KST)),
			table, Map.of(81L, "<:crest_81:1>", 5L, "<:crest_5:2>"), false);

		assertThat(embed.getFields().getFirst().getValue())
			.isEqualTo("<:crest_81:1> **Barça** (2위) vs <:crest_5:2> **Bayern** (1위) `빅매치`");
	}

	@Test
	@DisplayName("분데스리가(18팀)는 16위부터 강등권으로 요약한다")
	void summarizesBundesligaRelegationZone() {
		List<Table> table = new ArrayList<>();
		for (int position = 1; position <= 18; position++) {
			table.add(new Table(position, team(1000 + position, "T" + position, "Team " + position), 12, 0, 0, 0, 40 - position));
		}

		MessageEmbed embed = this.formatter.format(League.BUNDESLIGA, List.of(match(table.get(0).team(), table.get(1).team(), AT_0430_KST)),
			table, Map.of(), false);

		assertThat(embed.getTitle()).endsWith(" 분데스리가 브리핑");
		assertThat(embed.getFields()).filteredOn(Field::isInline).last()
			.satisfies(field -> {
				assertThat(field.getName()).isEqualTo("강등권");
				assertThat(field.getValue()).isEqualTo("16. T16 **24점**\n17. T17 **23점**\n18. T18 **22점**");
			});
	}

	private static List<Table> standings() {
		List<Table> table = new ArrayList<>();
		for (int position = 1; position <= 20; position++) {
			Team team = switch (position) {
				case 1 -> ARS;
				case 2 -> MCI;
				case 4 -> LIV;
				case 6 -> BRE;
				case 7 -> LEE;
				case 18 -> SUN;
				default -> team(1000 + position, "T" + position, "Team " + position);
			};
			int points = switch (position) {
				case 1 -> 29;
				case 2 -> 23;
				case 3, 4 -> 22;
				default -> 30 - position;
			};
			table.add(new Table(position, team, 12, 0, 0, 0, points));
		}
		return table;
	}

	@Test
	@DisplayName("자정을 넘긴 킥오프에는 날짜를 붙이고, 라운드는 첫 킥오프 경기 기준으로 표시한다")
	void labelsNextDayKickoffs() {
		// 12월 6일(일) 밤 21:30 KST, 12월 7일(월) 새벽 2:30 KST. API는 늦은 경기(밀린 9라운드)를 먼저 준다.
		Match late = new Match(2L, ZonedDateTime.parse("2026-12-06T17:30:00Z"), "TIMED", BRE, LEE, null, 9);
		Match early = new Match(1L, ZonedDateTime.parse("2026-12-06T12:30:00Z"), "TIMED", LIV, SUN, null, 15);

		MessageEmbed embed = this.formatter.format(League.EPL, List.of(late, early), List.of(), Map.of(), false);

		assertThat(embed.getTitle()).isEqualTo("12월 6일(일) EPL 브리핑");
		assertThat(embed.getAuthor().getName()).isEqualTo("Premier League · 15라운드");
		assertThat(embed.getFields()).extracting(Field::getName)
			.startsWith("밤 21:30", "12월 7일(월) 새벽 2:30");
	}

	private static Match match(Team home, Team away, ZonedDateTime utcDate) {
		return new Match(1L, utcDate, "TIMED", home, away, null, 13);
	}

	private static Team team(long id, String tla, String shortName) {
		return new Team(id, shortName, shortName, tla, null);
	}
}
