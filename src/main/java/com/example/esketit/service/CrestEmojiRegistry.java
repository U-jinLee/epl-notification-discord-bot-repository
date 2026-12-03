package com.example.esketit.service;

import java.time.Duration;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.entities.Icon;
import net.dv8tion.jda.api.entities.emoji.ApplicationEmoji;
import net.dv8tion.jda.api.requests.RestAction;

import com.example.esketit.common.http.HttpTimeouts;
import com.example.esketit.dto.Team;

import lombok.extern.slf4j.Slf4j;

/**
 * 구단 엠블럼을 봇의 애플리케이션 이모지({@code crest_57} 등, 숫자는 팀 id)로 관리한다.
 * 애플리케이션 이모지는 봇 계정에 속해 서버 이모지 칸이나 서버 관리 권한 없이 어느 서버에서든 쓸 수 있다.
 * 이모지가 없으면 엠블럼을 받아 새로 등록한다.
 * 상태를 따로 들고 있지 않고 매번 이모지 목록을 조회하므로, 개발자 포털에서 이모지를 지워도 다시 맞춰진다.
 */
@Slf4j
@Component
public class CrestEmojiRegistry {

	static final String NAME_PREFIX = "crest_";
	/** 디스코드 이모지 이미지 최대 크기 */
	private static final int MAX_ICON_BYTES = 256 * 1024;
	private static final List<String> SUPPORTED_EXTENSIONS = List.of("png", "jpg", "jpeg", "gif", "webp");

	/** 디스코드 요청 하나를 기다리는 최대 시간. 레이트 리밋에 걸리면 JDA는 제한이 풀릴 때까지 기다리므로 상한을 둔다. */
	private static final Duration DISCORD_TIMEOUT = Duration.ofSeconds(10);
	/** 한 번의 브리핑에서 새 이모지 등록에 쓸 수 있는 시간. 남은 팀은 다음 브리핑 때 등록한다. */
	private static final Duration REGISTER_BUDGET = Duration.ofSeconds(30);

	private final JDA jda;
	private final RestClient restClient;

	public CrestEmojiRegistry(JDA jda) {
		this.jda = jda;
		this.restClient = RestClient.builder().requestFactory(HttpTimeouts.requestFactory()).build();
	}

	/**
	 * 팀들의 엠블럼 이모지 멘션을 돌려준다. 실패는 예외로 던지지 않고 로그만 남긴다.
	 * 준비하지 못한 팀은 결과에서 빠지며, 호출하는 쪽은 그 팀을 이모지 없이 표시하면 된다.
	 *
	 * @return 팀 id → 이모지 멘션 (예: {@code <:crest_57:123>})
	 */
	public Map<Long, String> mentionsFor(Collection<Team> teams) {
		Map<Long, String> mentions = new HashMap<>();
		try {
			List<ApplicationEmoji> existing = await(this.jda.retrieveApplicationEmojis());
			for (ApplicationEmoji emoji : existing) {
				teamIdOf(emoji.getName()).ifPresent(id -> mentions.put(id, emoji.getAsMention()));
			}

			long freeSlots = ApplicationEmoji.MAX_APPLICATION_EMOJIS - existing.size();
			long deadline = System.nanoTime() + REGISTER_BUDGET.toNanos();
			for (Team team : teams) {
				if (team.id() == null || mentions.containsKey(team.id())) {
					continue;
				}
				if (System.nanoTime() > deadline) {
					log.info("이모지 등록 시간({}초)을 다 써서 남은 팀은 다음 브리핑 때 등록합니다.", REGISTER_BUDGET.toSeconds());
					break;
				}
				if (freeSlots <= 0) {
					log.warn("애플리케이션 이모지 한도({}개)에 도달해 엠블럼 이모지를 새로 등록할 수 없습니다.",
						ApplicationEmoji.MAX_APPLICATION_EMOJIS);
					break;
				}
				Optional<String> registered = register(team);
				if (registered.isPresent()) {
					mentions.put(team.id(), registered.get());
					freeSlots--;
				}
			}
		} catch (RuntimeException e) {
			log.warn("엠블럼 이모지를 준비하지 못했습니다. 이모지 없이 전송합니다.", e);
		}

		Map<Long, String> result = new HashMap<>();
		for (Team team : teams) {
			if (team.id() != null && mentions.containsKey(team.id())) {
				result.put(team.id(), mentions.get(team.id()));
			}
		}
		return Map.copyOf(result);
	}

	/** {@code crest_57} → 57. 이 봇이 만든 이름 형식이 아니면 비어 있다. */
	static Optional<Long> teamIdOf(String emojiName) {
		if (!emojiName.startsWith(NAME_PREFIX)) {
			return Optional.empty();
		}
		try {
			return Optional.of(Long.parseLong(emojiName.substring(NAME_PREFIX.length())));
		} catch (NumberFormatException e) {
			return Optional.empty();
		}
	}

	private Optional<String> register(Team team) {
		String url = team.crest();
		String extension = url == null ? "" : url.substring(url.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
		if (!SUPPORTED_EXTENSIONS.contains(extension)) {
			log.info("[{}] 디스코드가 지원하지 않는 엠블럼 형식이라 이모지를 만들지 않습니다: {}", team.tla(), url);
			return Optional.empty();
		}

		try {
			byte[] image = this.restClient.get().uri(url).retrieve().body(byte[].class);
			if (image == null || image.length > MAX_ICON_BYTES) {
				log.info("[{}] 엠블럼 이미지가 비었거나 너무 커서 이모지를 만들지 않습니다: {}", team.tla(), url);
				return Optional.empty();
			}
			String name = NAME_PREFIX + team.id();
			ApplicationEmoji emoji = await(this.jda.createApplicationEmoji(name,
				Icon.from(image, Icon.IconType.fromExtension(extension))));
			log.info("엠블럼 이모지 등록: {} ({})", emoji.getName(), team.tla());
			return Optional.of(emoji.getAsMention());
		} catch (RuntimeException e) {
			log.warn("[{}] 엠블럼 이모지 등록 실패: {}", team.tla(), url, e);
			return Optional.empty();
		}
	}

	/**
	 * 디스코드 요청 결과를 {@link #DISCORD_TIMEOUT}까지만 기다린다. {@code complete()}와 달리 레이트 리밋으로 무한정 기다리지 않는다.
	 *
	 * @throws IllegalStateException 시간 안에 끝나지 않았거나 요청이 실패했을 때
	 */
	private static <T> T await(RestAction<T> action) {
		CompletableFuture<T> future = action.submit();
		try {
			return future.get(DISCORD_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS);
		} catch (TimeoutException e) {
			future.cancel(true);
			throw new IllegalStateException("디스코드 응답이 " + DISCORD_TIMEOUT.toSeconds() + "초 안에 오지 않았습니다.", e);
		} catch (ExecutionException e) {
			throw new IllegalStateException("디스코드 요청 실패", e.getCause());
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException("디스코드 응답을 기다리던 중 인터럽트", e);
		}
	}
}
