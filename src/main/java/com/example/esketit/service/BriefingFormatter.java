package com.example.esketit.service;

import static java.util.stream.Collectors.*;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.springframework.stereotype.Component;

import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.utils.MarkdownSanitizer;

import com.example.esketit.common.constants.League;
import com.example.esketit.common.constants.StandingZone;
import com.example.esketit.dto.MatchResponseDto.Match;
import com.example.esketit.dto.StandingResponseDto.StandingGroup.Table;
import com.example.esketit.dto.Team;

/**
 * 하루치 경기와 순위로 디스코드 "아침 브리핑" 임베드를 만든다. 외부 호출이 없는 순수 로직이다.
 */
@Component
public class BriefingFormatter {

	/** 리그 엠블럼 첨부 파일 이름. 임베드의 작성자 아이콘과 썸네일이 이 파일을 가리킨다. */
	public static final String EMBLEM_FILE_NAME = "emblem.png";
	/** 두 팀 모두 이 순위 이내면 빅매치로 표시한다. */
	static final int BIG_MATCH_MAX_RANK = 8;

	private static final String EMBLEM_ATTACHMENT = "attachment://" + EMBLEM_FILE_NAME;
	private static final String FOOTER = "Made by JINJIN";
	private static final char NO_BREAK_SPACE = ' ';
	private static final ZoneId KST = ZoneId.of("Asia/Seoul");
	private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("M월 d일(E)", Locale.KOREAN);
	private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("H:mm");

	/**
	 * 브리핑 임베드를 만든다.
	 *
	 * @param matches     오늘 경기 목록, 비어 있으면 안 된다
	 * @param table       전체 순위표, 없으면 빈 리스트 (순위 표기와 순위 요약을 생략)
	 * @param crestEmojis 팀 id → 커스텀 이모지 멘션, 없는 팀은 이모지 없이 표시
	 * @param withEmblem  {@code true}면 첨부 파일 {@value #EMBLEM_FILE_NAME}을 작성자 아이콘과 썸네일로 쓴다
	 * @throws IllegalArgumentException matches가 비어 있을 때
	 */
	public MessageEmbed format(League league, List<Match> matches, List<Table> table,
		Map<Long, String> crestEmojis, boolean withEmblem) {
		if (matches.isEmpty()) {
			throw new IllegalArgumentException("경기가 없으면 브리핑을 만들 수 없습니다: league=" + league.getCode());
		}

		Map<Long, Integer> ranks = table.stream()
			.filter(row -> row.team() != null && row.team().id() != null)
			.collect(toMap(row -> row.team().id(), Table::position, (first, second) -> first));
		List<Match> byKickoff = matches.stream().sorted(Comparator.comparing(Match::utcDate)).toList();
		Map<ZonedDateTime, List<Match>> slots = byKickoff.stream()
			.collect(groupingBy(match -> match.utcDate().withZoneSameInstant(KST), LinkedHashMap::new, toList()));
		ZonedDateTime firstKickoff = slots.keySet().iterator().next();
		LocalDate titleDate = firstKickoff.toLocalDate();
		boolean onePeriod = slots.keySet().stream()
			.allMatch(kickoff -> kickoff.toLocalDate().equals(titleDate) && dayPeriod(kickoff).equals(dayPeriod(firstKickoff)));

		EmbedBuilder embed = new EmbedBuilder()
			.setColor(league.getColor())
			.setAuthor(league.getName() + matchdayLabel(byKickoff), null, withEmblem ? EMBLEM_ATTACHMENT : null)
			.setTitle(DATE_FORMAT.format(firstKickoff) + (onePeriod ? " " + dayPeriod(firstKickoff) : "")
				+ " " + league.getDisplayName() + " 브리핑")
			.setDescription("**%d경기**가 열립니다. 첫 킥오프는 **%s** (한국 시간)"
				.formatted(matches.size(), kickoffLabel(firstKickoff)))
			.setFooter(FOOTER);
		if (withEmblem) {
			embed.setThumbnail(EMBLEM_ATTACHMENT);
		}

		slots.forEach((kickoff, games) -> addLinesAsFields(embed, slotLabel(kickoff, titleDate),
			games.stream().map(match -> matchLine(match, ranks, crestEmojis)).toList()));

		for (StandingZone zone : league.getSummaryZones()) {
			List<Table> rows = slice(table, zone);
			if (!rows.isEmpty()) {
				embed.addField(zone.title(),
					rows.stream().map(row -> summaryLine(row, crestEmojis)).collect(joining("\n")), true);
			}
		}

		if (league.getTableUrl() != null) {
			embed.addField(EmbedBuilder.ZERO_WIDTH_SPACE, "[전체 순위 보기](" + league.getTableUrl() + ")", false);
		}
		return embed.build();
	}

	/** 브리핑에 엠블럼이 표시될 팀: 오늘 경기하는 팀과 순위 요약에 나오는 팀. */
	public Set<Team> teamsShown(League league, List<Match> matches, List<Table> table) {
		Set<Team> teams = new LinkedHashSet<>();
		for (Match match : matches) {
			teams.add(match.homeTeam());
			teams.add(match.awayTeam());
		}
		for (StandingZone zone : league.getSummaryZones()) {
			slice(table, zone).forEach(row -> teams.add(row.team()));
		}
		teams.remove(null);
		return teams;
	}

	private static String matchLine(Match match, Map<Long, Integer> ranks, Map<Long, String> crestEmojis) {
		Integer homeRank = rankOf(match.homeTeam(), ranks);
		Integer awayRank = rankOf(match.awayTeam(), ranks);
		boolean bigMatch = homeRank != null && awayRank != null
			&& homeRank <= BIG_MATCH_MAX_RANK && awayRank <= BIG_MATCH_MAX_RANK;

		return teamLabel(match.homeTeam(), homeRank, crestEmojis)
			+ " vs "
			+ teamLabel(match.awayTeam(), awayRank, crestEmojis)
			+ (bigMatch ? " `빅매치`" : "");
	}

	private static String teamLabel(Team team, Integer rank, Map<Long, String> crestEmojis) {
		return emojiPrefix(team, crestEmojis) + "**" + teamName(team) + "**" + (rank == null ? "" : " (" + rank + "위)");
	}

	/**
	 * 순위 요약 한 줄. 인라인 필드는 칸이 좁아(약 150px) 팀 이름이 길면 승점이 다음 줄로 밀리므로,
	 * 약칭(TLA)을 쓰고 약칭과 승점 사이는 줄바꿈되지 않는 공백으로 잇는다.
	 */
	private static String summaryLine(Table row, Map<Long, String> crestEmojis) {
		Team team = row.team();
		String label = team != null && team.tla() != null ? team.tla() : teamName(team);
		return row.position() + ". " + emojiPrefix(team, crestEmojis) + label + NO_BREAK_SPACE + "**" + row.points() + "점**";
	}

	private static String emojiPrefix(Team team, Map<Long, String> crestEmojis) {
		String emoji = team == null || team.id() == null ? null : crestEmojis.get(team.id());
		return emoji == null ? "" : emoji + " ";
	}

	private static String teamName(Team team) {
		if (team == null) {
			return "미정";
		}
		return MarkdownSanitizer.escape(Objects.requireNonNullElse(team.shortName(), Objects.toString(team.name(), "미정")));
	}

	private static Integer rankOf(Team team, Map<Long, Integer> ranks) {
		return team == null || team.id() == null ? null : ranks.get(team.id());
	}

	private static List<Table> slice(List<Table> table, StandingZone zone) {
		int from = Math.min(zone.from(), table.size());
		int to = Math.min(zone.to(), table.size());
		return from < to ? table.subList(from, to) : List.of();
	}

	/** 필드 값 제한(1024자)을 넘으면 이름 없는 필드로 이어 붙인다. */
	private static void addLinesAsFields(EmbedBuilder embed, String name, List<String> lines) {
		List<String> chunks = new ArrayList<>();
		StringBuilder value = new StringBuilder();
		for (String line : lines) {
			if (!value.isEmpty() && value.length() + 1 + line.length() > MessageEmbed.VALUE_MAX_LENGTH) {
				chunks.add(value.toString());
				value.setLength(0);
			}
			if (!value.isEmpty()) {
				value.append('\n');
			}
			value.append(line);
		}
		chunks.add(value.toString());

		for (int i = 0; i < chunks.size(); i++) {
			embed.addField(i == 0 ? name : EmbedBuilder.ZERO_WIDTH_SPACE, chunks.get(i), false);
		}
	}

	private static String matchdayLabel(List<Match> matches) {
		return matches.stream()
			.map(Match::matchday)
			.filter(Objects::nonNull)
			.findFirst()
			.map(matchday -> " · " + matchday + "라운드")
			.orElse("");
	}

	/**
	 * 시간대 필드 이름. 경기 조회는 UTC 날짜 기준이라 자정을 넘긴 킥오프가 섞이므로,
	 * 제목 날짜와 다른 날의 킥오프에는 날짜를 붙인다.
	 */
	private static String slotLabel(ZonedDateTime kickoff, LocalDate titleDate) {
		return (kickoff.toLocalDate().equals(titleDate) ? "" : DATE_FORMAT.format(kickoff) + " ") + kickoffLabel(kickoff);
	}

	private static String kickoffLabel(ZonedDateTime kickoff) {
		return dayPeriod(kickoff) + " " + TIME_FORMAT.format(kickoff);
	}

	private static String dayPeriod(ZonedDateTime time) {
		int hour = time.getHour();
		if (hour < 6) {
			return "새벽";
		}
		if (hour < 12) {
			return "오전";
		}
		return hour < 18 ? "오후" : "밤";
	}
}
