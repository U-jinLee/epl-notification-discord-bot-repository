package com.example.esketit.common.constants;

import java.util.Objects;

/**
 * 순위표의 한 구간(예: 챔스권, 강등권).
 *
 * @param title 구간 이름
 * @param from  시작 인덱스(포함, 0부터)
 * @param to    끝 인덱스(제외). 끝까지면 {@link Integer#MAX_VALUE}
 */
public record StandingZone(String title, int from, int to) {

	public static final int TO_END = Integer.MAX_VALUE;

	public StandingZone {
		Objects.requireNonNull(title, "title");
		if (from < 0 || from >= to) {
			throw new IllegalArgumentException(
				"잘못된 순위 구간: title=%s, from=%d, to=%d".formatted(title, from, to));
		}
	}
}
