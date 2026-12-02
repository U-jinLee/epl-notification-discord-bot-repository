package com.example.esketit.common.constants;

import static com.example.esketit.common.constants.StandingZone.TO_END;

import java.util.List;
import java.util.function.Function;

import com.example.esketit.dto.Team;

import lombok.Getter;

/**
 * football-data.org가 제공하는 리그와, 리그마다 달라지는 디스코드 표시 설정.
 */
@Getter
public enum League {
	EPL("PL", "English Premier League", "EPL", null, Team::tla, List.of(
		new StandingZone("Champions League", 0, 4),
		new StandingZone("Europa League", 4, 5),
		new StandingZone("Conference League", 5, 7),
		new StandingZone("Mid Zone", 7, 17),
		new StandingZone("Relegation Zone", 17, TO_END)
	)),
	CHAMPIONS_LEAGUE("CL", "UEFA Champions League", "Champions League",
		"https://crests.football-data.org/CL.png", Team::shortName, List.of(
		new StandingZone("16강 진출 팀", 0, 8),
		new StandingZone("Playoff 진출 팀", 8, 24),
		new StandingZone("조별리그 탈락 팀", 24, TO_END)
	)),
	LA_LIGA("PD", "La Liga"),
	BUNDESLIGA("BL1", "Bundesliga"),
	SERIE_A("SA", "Serie A"),
	LIGUE_1("FL1", "Ligue 1");

	/** API의 리그 코드 (예: PL) */
	private final String code;
	/** 리그 정식 이름, 로그에 쓴다 */
	private final String name;
	/** 디스코드 메시지 제목에 들어가는 이름 */
	private final String displayName;
	/** 임베드 썸네일 URL, 없으면 null */
	private final String thumbnailUrl;
	/** 경기 일정에 팀을 표시하는 방법 */
	private final Function<Team, String> teamLabel;
	/** 순위표를 나눠 보여줄 구간 */
	private final List<StandingZone> zones;

	/** 별도 설정이 없는 리그: 정식 이름으로 표시하고 순위표는 한 구간으로 보여준다. */
	League(String code, String name) {
		this(code, name, name, null, Team::shortName, List.of(new StandingZone("전체 순위", 0, TO_END)));
	}

	League(String code, String name, String displayName, String thumbnailUrl,
		Function<Team, String> teamLabel, List<StandingZone> zones) {
		this.code = code;
		this.name = name;
		this.displayName = displayName;
		this.thumbnailUrl = thumbnailUrl;
		this.teamLabel = teamLabel;
		this.zones = List.copyOf(zones);
	}

	public String getMatchTitle() {
		return "⚽ 오늘의 " + this.displayName + " 경기 일정";
	}

	public String getStandingTitle() {
		return "📊 현재 " + this.displayName + " 순위";
	}
}
