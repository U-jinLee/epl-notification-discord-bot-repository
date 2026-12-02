package com.example.esketit.service;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.example.esketit.common.constants.League;
import com.example.esketit.common.constants.StandingZone;
import com.example.esketit.dto.MatchResponseDto.Match;
import com.example.esketit.dto.StandingResponseDto;
import com.example.esketit.dto.StandingResponseDto.StandingGroup;
import com.example.esketit.dto.StandingResponseDto.StandingGroup.Table;
import com.example.esketit.dto.Team;
import com.example.esketit.service.DiscordSender.EmbedField;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * DiscordFootballNotifier는 축구 경기 일정과 순위 정보를 디스코드 채널로 전송하는 역할을 합니다. <br>
 * <br>
 * FootballService를 통해 데이터를 가져오고, DiscordSender를 사용하여 디스코드에 메시지를 보냅니다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DiscordFootballNotifier {

	private static final ZoneId KST = ZoneId.of("Asia/Seoul");
	private static final DateTimeFormatter MATCH_TIME_FORMAT = DateTimeFormatter.ofPattern("MM월 dd일 HH:mm");
	private static final int MATCH_COLOR = 0x1E90FF;
	private static final int STANDING_COLOR = 0x3C1053; // 프리미어리그 보라색
	private static final String TOTAL_STANDING_TYPE = "TOTAL";

	private final FootballService footballService;
	private final DiscordSender discordSender;

	/**
	 * 오늘 리그 경기가 있으면 현재 순위와 경기 일정을 디스코드로 전송한다. 경기가 없으면 아무것도 보내지 않는다.
	 *
	 * @throws com.example.esketit.common.exception.FootballApiException 경기/순위 조회에 실패했을 때
	 */
	public void notifyToday(League league) {
		List<Match> matches = this.footballService.getMatches(league).matches();
		if (matches.isEmpty()) {
			log.info("[{}] 오늘 예정된 경기가 없어 알림을 보내지 않습니다.", league.getName());
			return;
		}

		sendStandings(league);
		sendMatches(league, matches);
	}

	private void sendMatches(League league, List<Match> matches) {
		List<EmbedField> fields = new ArrayList<>(matches.size());
		for (Match match : matches) {
			fields.add(new EmbedField(
				"경기 " + (fields.size() + 1),
				formatMatch(match, league.getTeamLabel()),
				true
			));
		}

		this.discordSender.sendEmbed(league.getMatchTitle(), MATCH_COLOR, league.getThumbnailUrl(), fields);
	}

	private void sendStandings(League league) {
		findTotalTable(this.footballService.getStandings(league)).ifPresentOrElse(
			table -> this.discordSender.sendEmbed(
				league.getStandingTitle(),
				STANDING_COLOR,
				league.getThumbnailUrl(),
				toZoneFields(league.getZones(), table)
			),
			() -> log.warn("[{}] 전체 순위표(TOTAL)를 찾지 못해 순위 전송을 건너뜁니다.", league.getName())
		);
	}

	private Optional<List<Table>> findTotalTable(StandingResponseDto standings) {
		return standings.standings().stream()
			.filter(group -> TOTAL_STANDING_TYPE.equals(group.type()))
			.map(StandingGroup::table)
			.filter(table -> !table.isEmpty())
			.findFirst();
	}

	private List<EmbedField> toZoneFields(List<StandingZone> zones, List<Table> table) {
		List<EmbedField> fields = new ArrayList<>(zones.size());
		for (StandingZone zone : zones) {
			int from = Math.min(zone.from(), table.size());
			int to = Math.min(zone.to(), table.size());
			if (from >= to) {
				continue;
			}

			String body = table.subList(from, to).stream()
				.map(this::formatStanding)
				.collect(Collectors.joining());
			fields.add(new EmbedField(zone.title(), body, false));
		}
		return fields;
	}

	private String formatMatch(Match match, Function<Team, String> teamLabel) {
		return String.format(
			"**%s** vs **%s**\n %s",
			teamLabel.apply(match.homeTeam()),
			teamLabel.apply(match.awayTeam()),
			MATCH_TIME_FORMAT.format(match.utcDate().withZoneSameInstant(KST))
		);
	}

	private String formatStanding(Table team) {
		return String.format(
			" **%d위. %s** - %d승 %d무 %d패 (%d 경기)\n",
			team.position(),
			team.team().shortName(),
			team.won(),
			team.draw(),
			team.lost(),
			team.playedGames()
		);
	}
}
