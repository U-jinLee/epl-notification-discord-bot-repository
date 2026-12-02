package com.example.esketit.dto;

import java.util.List;

public record StandingResponseDto(List<StandingGroup> standings) {

	/** 응답에 standings가 없으면 빈 리스트로 두고, 불변 복사본을 보관한다. */
	public StandingResponseDto {
		standings = standings == null ? List.of() : List.copyOf(standings);
	}

	public record StandingGroup(
		String stage,
		String type,
		String group,
		List<Table> table) {

		/** 응답에 table이 없으면 빈 리스트로 두고, 불변 복사본을 보관한다. */
		public StandingGroup {
			table = table == null ? List.of() : List.copyOf(table);
		}

		public record Table(Integer position,
							Team team,
							Integer playedGames,
							Integer won,
							Integer draw,
							Integer lost,
							Integer points) {
		}
	}
}
