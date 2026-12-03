package com.example.esketit.dto;

/**
 * @param id  football-data.org 팀 id. 약칭(TLA)은 리그를 넘나들면 겹칠 수 있어(예: 바르셀로나와 바이에른 모두 FCB) 팀을 구분할 때는 id를 쓴다
 * @param tla 표시용 약칭
 */
public record Team(
	Long id,
	String name,
	String shortName,
	String tla,
	String crest
) {
}
