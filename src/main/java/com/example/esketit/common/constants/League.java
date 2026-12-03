package com.example.esketit.common.constants;

import static com.example.esketit.common.constants.StandingZone.TO_END;

import java.util.List;

import lombok.Getter;

/**
 * football-data.org가 제공하는 리그와, 리그마다 달라지는 디스코드 브리핑 설정.
 */
@Getter
public enum League {
	EPL("PL", "Premier League", "EPL", 0x8B5CF6, "https://www.premierleague.com/tables", List.of(
		new StandingZone("선두권", 0, 4),
		new StandingZone("유럽 대항전권", 4, 7),
		new StandingZone("강등권", 17, TO_END)
	)),
	CHAMPIONS_LEAGUE("CL", "UEFA Champions League", "챔피언스리그", 0x1E90FF,
		"https://www.uefa.com/uefachampionsleague/standings/", List.of(
		new StandingZone("선두권", 0, 4),
		new StandingZone("16강 직행 경계", 6, 10),
		new StandingZone("플레이오프 경계", 22, 26)
	)),
	LA_LIGA("PD", "La Liga", "라리가", 0xEE8707, "https://www.laliga.com/en-GB/laliga-easports/standing", List.of(
		new StandingZone("선두권", 0, 4),
		new StandingZone("유럽 대항전권", 4, 7),
		new StandingZone("강등권", 17, TO_END)
	)),
	/** 18팀 리그, 강등권에 16위(승강 플레이오프)를 포함한다. */
	BUNDESLIGA("BL1", "Bundesliga", "분데스리가", 0xD20515, "https://www.bundesliga.com/en/bundesliga/table", List.of(
		new StandingZone("선두권", 0, 4),
		new StandingZone("유럽 대항전권", 4, 7),
		new StandingZone("강등권", 15, TO_END)
	)),
	SERIE_A("SA", "Serie A", "세리에 A", 0x008FD7, "https://en.legaseriea.it/serie-a/standings", List.of(
		new StandingZone("선두권", 0, 4),
		new StandingZone("유럽 대항전권", 4, 7),
		new StandingZone("강등권", 17, TO_END)
	)),
	LIGUE_1("FL1", "Ligue 1");

	private static final int DEFAULT_COLOR = 0x1E90FF;

	/** API의 리그 코드 (예: PL) */
	private final String code;
	/** 리그 정식 이름, 브리핑 상단과 로그에 쓴다 */
	private final String name;
	/** 브리핑 제목에 들어가는 짧은 이름 */
	private final String displayName;
	/** 임베드 왼쪽 띠 색 (0xRRGGBB) */
	private final int color;
	/** "전체 순위 보기" 링크, 없으면 null */
	private final String tableUrl;
	/** 브리핑에 요약해 보여줄 순위 구간 */
	private final List<StandingZone> summaryZones;

	/** 별도 설정이 없는 리그: 정식 이름으로 표시하고 선두권만 요약한다. */
	League(String code, String name) {
		this(code, name, name, DEFAULT_COLOR, null, List.of(new StandingZone("선두권", 0, 4)));
	}

	League(String code, String name, String displayName, int color, String tableUrl, List<StandingZone> summaryZones) {
		this.code = code;
		this.name = name;
		this.displayName = displayName;
		this.color = color;
		this.tableUrl = tableUrl;
		this.summaryZones = List.copyOf(summaryZones);
	}

	/** football-data.org가 제공하는 리그 엠블럼 이미지 주소 */
	public String getEmblemUrl() {
		return "https://crests.football-data.org/" + this.code + ".png";
	}
}
