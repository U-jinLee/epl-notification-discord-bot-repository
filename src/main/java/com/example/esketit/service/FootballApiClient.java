package com.example.esketit.service;

import java.time.Duration;
import java.time.LocalDate;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import com.example.esketit.common.constants.League;
import com.example.esketit.common.exception.FootballApiException;
import com.example.esketit.common.http.HttpTimeouts;
import com.example.esketit.dto.MatchResponseDto;
import com.example.esketit.dto.StandingResponseDto;

/**
 * football-data.org v4 API 클라이언트.
 */
@Component
public class FootballApiClient {

	private static final String BASE_URL = "https://api.football-data.org/v4";
	private static final String AUTH_TOKEN = "X-Auth-Token";
	private static final String MATCHES_URI = "/competitions/{code}/matches?dateFrom={date}&dateTo={date}";
	private static final String STANDINGS_URI = "/competitions/{code}/standings";

	/** 무료 플랜 호출 제한(분당 10회) 안에 들도록 요청 사이에 두는 최소 간격 */
	static final Duration DEFAULT_MIN_INTERVAL = Duration.ofMillis(6_500);

	private final RestClient restClient;
	private final long minIntervalNanos;
	private long lastRequestNanos;
	private boolean requested;

	@Autowired
	public FootballApiClient(@Value("${football.api.token}") String token) {
		this(RestClient.builder().requestFactory(HttpTimeouts.requestFactory()), token, DEFAULT_MIN_INTERVAL);
	}

	/** 테스트에서 MockRestServiceServer에 묶인 빌더와 짧은 간격을 넘기기 위한 생성자. */
	FootballApiClient(RestClient.Builder builder, String token, Duration minInterval) {
		this.restClient = builder
			.baseUrl(BASE_URL)
			.defaultHeader(AUTH_TOKEN, token)
			.build();
		this.minIntervalNanos = minInterval.toNanos();
	}

	/**
	 * 리그의 하루치 경기 목록을 조회한다.
	 *
	 * @throws FootballApiException HTTP 오류, 네트워크 오류, 응답 본문이 비어 있을 때
	 */
	public MatchResponseDto getMatches(League league, LocalDate date) {
		return getRequiredBody(league, MatchResponseDto.class, MATCHES_URI, Map.of("code", league.getCode(), "date", date));
	}

	/**
	 * 리그의 현재 순위를 조회한다.
	 *
	 * @throws FootballApiException HTTP 오류, 네트워크 오류, 응답 본문이 비어 있을 때
	 */
	public StandingResponseDto getStandings(League league) {
		return getRequiredBody(league, StandingResponseDto.class, STANDINGS_URI, Map.of("code", league.getCode()));
	}

	/**
	 * GET 요청의 응답 본문을 반환한다. 본문이 없거나 요청이 실패하면 null 대신 예외를 던진다.
	 */
	private <T> T getRequiredBody(League league, Class<T> responseType, String uri, Map<String, ?> uriVariables) {
		pace(league, uri);
		T body;
		try {
			body = this.restClient.get()
				.uri(uri, uriVariables)
				.retrieve()
				.body(responseType);
		} catch (RestClientResponseException e) {
			throw new FootballApiException(league, uri, "HTTP " + e.getStatusCode().value(), e);
		} catch (RestClientException e) {
			throw new FootballApiException(league, uri, "요청 실패", e);
		}

		if (body == null) {
			throw new FootballApiException(league, uri, "응답 본문이 비어 있음");
		}
		return body;
	}

	/** 직전 요청 후 최소 간격이 지나지 않았으면 남은 시간만큼 기다린다. */
	private synchronized void pace(League league, String uri) {
		if (this.requested) {
			long waitNanos = this.minIntervalNanos - (System.nanoTime() - this.lastRequestNanos);
			if (waitNanos > 0) {
				try {
					TimeUnit.NANOSECONDS.sleep(waitNanos);
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
					throw new FootballApiException(league, uri, "호출 간격 대기 중 인터럽트", e);
				}
			}
		}
		this.lastRequestNanos = System.nanoTime();
		this.requested = true;
	}
}
