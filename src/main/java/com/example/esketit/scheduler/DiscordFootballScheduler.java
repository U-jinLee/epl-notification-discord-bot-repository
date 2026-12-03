package com.example.esketit.scheduler;

import static com.example.esketit.common.constants.League.*;

import java.util.List;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.example.esketit.common.constants.League;
import com.example.esketit.service.DiscordFootballNotifier;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class DiscordFootballScheduler {

	/** 알림을 보낼 리그, 이 순서대로 전송한다. */
	private static final List<League> NOTIFY_LEAGUES = List.of(CHAMPIONS_LEAGUE, EPL, LA_LIGA, BUNDESLIGA, SERIE_A);

	private final DiscordFootballNotifier notifier;

	/**
	 * 매일 오전 10시에 오늘의 축구 경기 정보를 디스코드로 전송.
	 * 한 리그의 전송이 실패해도 나머지 리그는 계속 전송한다.
	 */
	@Scheduled(cron = "0 0 10 * * *", zone = "Asia/Seoul")
	public void sendTodayMatches() {
		for (League league : NOTIFY_LEAGUES) {
			try {
				this.notifier.notifyToday(league);
			} catch (RuntimeException e) {
				log.error("[{}] 오늘 경기 알림 전송 실패", league.getName(), e);
			}
		}
	}
}
