# Discord Football Notifier Bot

매일 아침 10시(KST), 그날 경기가 있는 리그의 **경기 일정**과 **현재 순위**를 Discord 채널에 자동으로 공지해주는 봇입니다.
현재 **EPL**과 **UEFA 챔피언스리그**를 지원합니다.

---

## 🚀 Features
1. **🔔 오늘의 EPL 경기 일정 자동 전송**
2. **🏆 EPL 순위표 자동 전송** (챔스권 / 유로파 / 컨퍼런스 / 중위권 / 강등권 구간별)
3. **🔔 오늘의 챔스 경기 일정 자동 전송**
4. **🏆 챔스 순위표 자동 전송** (16강 직행 / 플레이오프 / 탈락 구간별)
   - 매일 오전 10:00(KST)에 발송, 그날 경기가 없는 리그는 보내지 않음
   - football-data.org API 기반 최신 Matches 조회
   - 경기 일정 UTC → 한국 시간(KST) 자동 변환
   - 한 리그의 조회/전송이 실패해도 나머지 리그는 정상 전송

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
./gradlew bootRun   # 실행
./gradlew test      # 테스트 (토큰 없이 실행 가능)
```

## ➕ 리그 추가
알림 대상 리그는 `DiscordFootballScheduler`의 `NOTIFY_LEAGUES`에서 정합니다.
리그별 표시 이름, 썸네일, 순위 구간은 `League` enum에 정의되어 있으며,
별도 설정이 없는 리그(La Liga, Bundesliga, Serie A, Ligue 1)는 전체 순위를 한 구간으로 보여줍니다.
