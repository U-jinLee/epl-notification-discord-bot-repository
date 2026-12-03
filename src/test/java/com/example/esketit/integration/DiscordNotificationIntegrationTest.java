package com.example.esketit.integration;

import java.time.Duration;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;

import net.dv8tion.jda.api.JDA;

import com.example.esketit.common.constants.League;
import com.example.esketit.service.DiscordFootballNotifier;

/**
 * 실제 football-data API에서 오늘 경기/순위를 조회해 실제 Discord 채널로 전송한다.
 * {@code ./gradlew integrationTest}로만 실행되며, 프로젝트 루트의 .env가 필요하다.
 * 오늘 경기가 없는 리그는 아무것도 전송하지 않는다.
 */
@Tag("integration")
@SpringBootTest
@DirtiesContext
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class DiscordNotificationIntegrationTest {

	@Autowired
	DiscordFootballNotifier notifier;

	@Autowired
	JDA jda;

	@ParameterizedTest(name = "{0}")
	@EnumSource(value = League.class, names = {"CHAMPIONS_LEAGUE", "EPL", "LA_LIGA", "BUNDESLIGA", "SERIE_A"})
	@DisplayName("오늘의 경기 일정과 순위를 실제 디스코드 채널로 전송한다")
	void notifyToday(League league) {
		this.notifier.notifyToday(league);
	}

	/** 전송은 비동기(queue)라서, JDA를 종료하며 대기 중인 전송이 끝날 때까지 기다린다. */
	@AfterAll
	void flushPendingMessages() throws InterruptedException {
		this.jda.shutdown();
		this.jda.awaitShutdown(Duration.ofSeconds(30));
	}
}
