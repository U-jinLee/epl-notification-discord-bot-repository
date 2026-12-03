# Discord Football Notifier Bot

매일 아침 10시(KST), 그날 경기가 있는 리그마다 **경기 일정과 순위 요약을 담은 아침 브리핑**을 Discord 채널에 자동으로 공지해주는 봇입니다.
현재 **UEFA 챔피언스리그, EPL, 라리가, 분데스리가, 세리에 A**를 지원합니다.

---

## 🚀 Features
1. **☀️ 리그별 아침 브리핑** (매일 오전 10:00 KST, 그날 경기가 없는 리그는 보내지 않음)
   - 킥오프 시각(KST)별 경기 목록, 팀별 현재 순위, 두 팀 모두 8위 이내면 `빅매치` 표시
   - 리그별 순위 요약 (예: EPL 선두권 / 유럽 대항전권 / 강등권, 챔스 16강 직행·플레이오프 경계)
   - "전체 순위 보기" 링크, 리그 엠블럼
2. **🛡️ 구단 엠블럼 이모지**
   - 팀 엠블럼을 봇의 **애플리케이션 이모지**(`crest_<팀 id>`)로 자동 등록해 팀 이름 앞에 붙임
   - 서버 이모지 칸이나 서버 관리 권한을 쓰지 않음 (봇당 최대 2,000개)
3. **🧱 장애 대응**
   - 한 리그의 조회/전송이 실패해도 나머지 리그는 정상 전송
   - 엠블럼·순위를 준비하지 못해도 브리핑은 전송
   - football-data.org 무료 플랜 호출 제한(분당 10회)에 맞춰 요청 사이에 간격을 둠

## 📦 Tech Stack
| Layer           | Tech                     |
| --------------- | ------------------------ |
| Language        | Java 21                  |
| Framework       | Spring Boot 4            |
| Discord         | JDA 5                    |
| HTTP Client     | Spring RestClient        |
| Scheduler       | Spring Scheduler (cron)  |
| Hosting         | AWS EC2 (Amazon Linux)   |
| Build           | Gradle                   |

## ⚙️ 설정
아래 환경 변수가 필요합니다. 프로젝트 루트의 `.env` 파일(git에 올라가지 않음)이나 시스템 환경 변수로 지정합니다.

| 변수 | 설명 |
| --- | --- |
| `DISCORD_TOKEN` | Discord 봇 토큰 |
| `DISCORD_CHANNEL_ID` | 알림을 보낼 텍스트 채널 ID |
| `FOOTBALL_API_KEY` | [football-data.org](https://www.football-data.org/) API 키 |

```bash
./gradlew bootRun           # 실행
./gradlew test              # 단위 테스트 (토큰 없이 실행 가능)
./gradlew integrationTest   # 실제 API·Discord 채널로 전송 (.env 필요)
```

등록된 엠블럼 이모지는 [Discord Developer Portal](https://discord.com/developers/applications)의 앱 → **Emojis**에서 볼 수 있습니다.
예전 버전이 서버에 등록한 `crest_ars` 같은 서버 이모지는 더 이상 쓰지 않으니, 서버 설정 → 이모지에서 지워도 됩니다.

## ⏱️ API 호출 제한
football-data.org 무료 플랜은 **분당 10회**까지 호출할 수 있습니다.
브리핑은 리그마다 최대 2번 호출합니다(오늘 경기 조회 1번 + 경기가 있으면 순위 조회 1번).
지금 리그 5개면 최대 10번이라 한도와 같아서, 같은 1분 안에 호출이 하나만 더 생겨도 429 오류로 일부 리그 브리핑이 빠질 수 있습니다.

그래서 `FootballApiClient`는 요청 사이에 **6.5초** 간격을 둡니다(`DEFAULT_MIN_INTERVAL`).
다섯 리그 모두 경기가 있는 날에도 브리핑 전체가 1분 남짓이면 끝납니다.
유료 플랜을 쓰면 이 간격을 줄여도 됩니다.

## ➕ 리그 추가
알림 대상 리그는 `DiscordFootballScheduler`의 `NOTIFY_LEAGUES`에서 정합니다.
리그별 표시 이름, 색, 순위 링크, 순위 요약 구간은 `League` enum에 정의되어 있으며,
별도 설정이 없는 리그(현재 Ligue 1)는 선두권만 요약합니다.
리그를 추가하면 API 호출이 리그당 최대 2회 늘어나므로, 무료 플랜에서는 브리핑 전송이 그만큼 더 오래 걸립니다.
