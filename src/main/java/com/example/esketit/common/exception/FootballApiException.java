package com.example.esketit.common.exception;

import com.example.esketit.common.constants.League;

/**
 * football-data.org API 호출이 실패했을 때 던지는 예외.
 * HTTP 오류, 네트워크 오류, 빈 응답 본문을 이 예외 하나로 번역한다.
 */
public class FootballApiException extends RuntimeException {

	private final League league;

	public FootballApiException(League league, String uri, String reason) {
		super(message(league, uri, reason));
		this.league = league;
	}

	public FootballApiException(League league, String uri, String reason, Throwable cause) {
		super(message(league, uri, reason), cause);
		this.league = league;
	}

	public League getLeague() {
		return this.league;
	}

	private static String message(League league, String uri, String reason) {
		return "Football API 호출 실패: league=%s, uri=%s, reason=%s".formatted(league.getCode(), uri, reason);
	}
}
