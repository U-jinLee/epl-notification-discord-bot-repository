package com.example.esketit.dto;

import java.time.ZonedDateTime;
import java.util.List;

public record MatchResponseDto(List<Match> matches) {

    /** 응답에 matches가 없으면 빈 리스트로 두고, 불변 복사본을 보관한다. */
    public MatchResponseDto {
        matches = matches == null ? List.of() : List.copyOf(matches);
    }

    public record Match(
        Long id,
        ZonedDateTime utcDate,
        String status,
        Team homeTeam,
        Team awayTeam,
        Score score,
        Integer matchday
    ) {
    }

    public record Score(
        String winner,
        TimeScore fullTime
    ) {
        public record TimeScore(
            Integer home,
            Integer away
        ) {
        }
    }
}