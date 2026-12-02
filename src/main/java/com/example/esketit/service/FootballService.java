package com.example.esketit.service;

import java.time.Clock;
import java.time.LocalDate;

import org.springframework.stereotype.Service;

import com.example.esketit.common.constants.League;
import com.example.esketit.dto.MatchResponseDto;
import com.example.esketit.dto.StandingResponseDto;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class FootballService {

	private final FootballApiClient footballClient;
	private final Clock clock;

	/** 오늘(UTC 기준) 열리는 리그 경기 목록을 조회한다. */
	public MatchResponseDto getMatches(League league) {
		return this.footballClient.getMatches(league, LocalDate.now(this.clock));
	}

	public StandingResponseDto getStandings(League league) {
		return this.footballClient.getStandings(league);
	}
}
