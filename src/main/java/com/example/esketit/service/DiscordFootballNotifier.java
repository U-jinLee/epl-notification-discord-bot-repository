package com.example.esketit.service;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Component;

import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.utils.FileUpload;

import com.example.esketit.common.constants.League;
import com.example.esketit.dto.MatchResponseDto.Match;
import com.example.esketit.dto.StandingResponseDto;
import com.example.esketit.dto.StandingResponseDto.StandingGroup;
import com.example.esketit.dto.StandingResponseDto.StandingGroup.Table;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * DiscordFootballNotifier는 오늘 경기와 순위를 하나의 "아침 브리핑" 메시지로 디스코드 채널에 전송합니다. <br>
 * <br>
 * FootballService로 데이터를 가져오고, BriefingFormatter로 메시지를 만들어 DiscordSender로 보냅니다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DiscordFootballNotifier {

	private static final String TOTAL_STANDING_TYPE = "TOTAL";
	/** 오늘 열리지 않는 경기 상태 (football-data.org 기준) */
	private static final Set<String> NOT_PLAYED_STATUSES = Set.of("POSTPONED", "CANCELLED", "SUSPENDED");

	private final FootballService footballService;
	private final BriefingFormatter briefingFormatter;
	private final CrestEmojiRegistry crestEmojiRegistry;
	private final LeagueEmblemProvider leagueEmblemProvider;
	private final DiscordSender discordSender;

	/**
	 * 오늘 리그 경기가 있으면 경기 일정과 순위 요약을 담은 브리핑을 디스코드로 전송한다.
	 * 경기가 없으면 아무것도 보내지 않는다. 엠블럼 이모지나 리그 엠블럼을 준비하지 못해도 브리핑은 보낸다.
	 *
	 * 연기·취소·중단된 경기는 빼고 보여준다.
	 *
	 * @throws com.example.esketit.common.exception.FootballApiException 경기/순위 조회에 실패했을 때
	 * @throws IllegalStateException 설정된 디스코드 채널을 찾지 못했을 때 (조회 전에 확인한다)
	 */
	public void notifyToday(League league) {
		this.discordSender.checkChannel();
		List<Match> matches = this.footballService.getMatches(league).matches().stream()
			.filter(match -> !NOT_PLAYED_STATUSES.contains(match.status()))
			.toList();
		if (matches.isEmpty()) {
			log.info("[{}] 오늘 예정된 경기가 없어 알림을 보내지 않습니다.", league.getName());
			return;
		}

		List<Table> table = findTotalTable(this.footballService.getStandings(league)).orElseGet(() -> {
			log.warn("[{}] 전체 순위표(TOTAL)를 찾지 못해 순위 없이 보냅니다.", league.getName());
			return List.of();
		});
		Map<Long, String> crestEmojis = this.crestEmojiRegistry.mentionsFor(
			this.briefingFormatter.teamsShown(league, matches, table));
		Optional<byte[]> emblem = this.leagueEmblemProvider.emblemOnWhite(league);

		MessageEmbed briefing = this.briefingFormatter.format(league, matches, table, crestEmojis, emblem.isPresent());
		List<FileUpload> files = emblem
			.map(png -> List.of(FileUpload.fromData(png, BriefingFormatter.EMBLEM_FILE_NAME)))
			.orElse(List.of());
		this.discordSender.send(briefing, files);
	}

	private Optional<List<Table>> findTotalTable(StandingResponseDto standings) {
		return standings.standings().stream()
			.filter(group -> TOTAL_STANDING_TYPE.equals(group.type()))
			.map(StandingGroup::table)
			.filter(table -> !table.isEmpty())
			.findFirst();
	}
}
