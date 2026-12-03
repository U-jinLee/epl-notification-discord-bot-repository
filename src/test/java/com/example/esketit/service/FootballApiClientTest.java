package com.example.esketit.service;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

import java.time.Duration;
import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import com.example.esketit.common.constants.League;
import com.example.esketit.common.exception.FootballApiException;
import com.example.esketit.dto.MatchResponseDto;

class FootballApiClientTest {

	private static final String BASE_URL = "https://api.football-data.org/v4";

	private final RestClient.Builder builder = RestClient.builder();
	private final MockRestServiceServer server = MockRestServiceServer.bindTo(this.builder).build();
	private final FootballApiClient client = new FootballApiClient(this.builder, "test-token", Duration.ZERO);

	@Test
	@DisplayName("경기 조회 시 리그 코드와 날짜로 URI를 만들고 인증 헤더를 붙인다")
	void getMatches() {
		this.server.expect(requestTo(BASE_URL + "/competitions/PL/matches?dateFrom=2026-12-03&dateTo=2026-12-03"))
			.andExpect(header("X-Auth-Token", "test-token"))
			.andRespond(withSuccess("""
				{"matches": [{"id": 1, "utcDate": "2026-12-03T20:00:00Z", "status": "TIMED"}]}
				""", MediaType.APPLICATION_JSON));

		MatchResponseDto response = this.client.getMatches(League.EPL, LocalDate.of(2026, 12, 3));

		assertThat(response.matches()).hasSize(1);
		assertThat(response.matches().getFirst().id()).isEqualTo(1L);
		this.server.verify();
	}

	@Test
	@DisplayName("순위 조회 시 팀별 승점과 전적을 읽어 온다")
	void getStandings() {
		this.server.expect(requestTo(BASE_URL + "/competitions/PL/standings"))
			.andRespond(withSuccess("""
				{"standings": [{"stage": "REGULAR_SEASON", "type": "TOTAL", "table": [
				  {"position": 1, "team": {"id": 57, "shortName": "Arsenal", "tla": "ARS"},
				   "playedGames": 14, "won": 10, "draw": 3, "lost": 1, "points": 33}
				]}]}
				""", MediaType.APPLICATION_JSON));

		var table = this.client.getStandings(League.EPL).standings().getFirst().table();

		assertThat(table).singleElement().satisfies(row -> {
			assertThat(row.team().id()).isEqualTo(57L);
			assertThat(row.team().shortName()).isEqualTo("Arsenal");
			assertThat(row.points()).isEqualTo(33);
			assertThat(row.won()).isEqualTo(10);
		});
		this.server.verify();
	}

	@Test
	@DisplayName("HTTP 오류는 리그와 상태 코드를 담은 FootballApiException으로 번역한다")
	void httpErrorIsTranslated() {
		this.server.expect(requestTo(BASE_URL + "/competitions/CL/standings"))
			.andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));

		assertThatThrownBy(() -> this.client.getStandings(League.CHAMPIONS_LEAGUE))
			.isInstanceOf(FootballApiException.class)
			.hasMessageContaining("league=CL")
			.hasMessageContaining("HTTP 429")
			.hasCauseInstanceOf(org.springframework.web.client.RestClientResponseException.class)
			.extracting(e -> ((FootballApiException) e).getLeague())
			.isEqualTo(League.CHAMPIONS_LEAGUE);
	}

	@Test
	@DisplayName("응답 본문이 비어 있으면 null 대신 FootballApiException을 던진다")
	void emptyBodyThrows() {
		this.server.expect(requestTo(BASE_URL + "/competitions/PL/standings"))
			.andRespond(withSuccess());

		assertThatThrownBy(() -> this.client.getStandings(League.EPL))
			.isInstanceOf(FootballApiException.class)
			.hasMessageContaining("응답 본문이 비어 있음");
	}

	@Test
	@DisplayName("연속 요청 사이에 최소 간격을 둔다")
	void pacesConsecutiveRequests() {
		RestClient.Builder pacedBuilder = RestClient.builder();
		MockRestServiceServer pacedServer = MockRestServiceServer.bindTo(pacedBuilder).build();
		FootballApiClient pacedClient = new FootballApiClient(pacedBuilder, "test-token", Duration.ofMillis(300));
		String standings = """
			{"standings": []}
			""";
		pacedServer.expect(requestTo(BASE_URL + "/competitions/PL/standings"))
			.andRespond(withSuccess(standings, MediaType.APPLICATION_JSON));
		pacedServer.expect(requestTo(BASE_URL + "/competitions/PD/standings"))
			.andRespond(withSuccess(standings, MediaType.APPLICATION_JSON));

		long start = System.nanoTime();
		pacedClient.getStandings(League.EPL);
		pacedClient.getStandings(League.LA_LIGA);

		assertThat(Duration.ofNanos(System.nanoTime() - start)).isGreaterThanOrEqualTo(Duration.ofMillis(300));
		pacedServer.verify();
	}
}
