package com.example.esketit.service;

import java.time.LocalDate;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import com.example.esketit.common.constants.League;
import com.example.esketit.common.exception.FootballApiException;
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

	private final RestClient restClient;

	@Autowired
	public FootballApiClient(@Value("${football.api.token}") String token) {
		this(RestClient.builder(), token);
	}

	/** 테스트에서 MockRestServiceServer에 묶인 빌더를 넘기기 위한 생성자. */
	FootballApiClient(RestClient.Builder builder, String token) {
		this.restClient = builder
			.baseUrl(BASE_URL)
			.defaultHeader(AUTH_TOKEN, token)
			.build();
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
}
