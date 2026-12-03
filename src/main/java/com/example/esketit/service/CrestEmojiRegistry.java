package com.example.esketit.service;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.entities.Icon;
import net.dv8tion.jda.api.entities.emoji.ApplicationEmoji;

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

	private final JDA jda;
	private final RestClient restClient;

	public CrestEmojiRegistry(JDA jda) {
		this.jda = jda;
		this.restClient = RestClient.create();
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
			List<ApplicationEmoji> existing = this.jda.retrieveApplicationEmojis().complete();
			for (ApplicationEmoji emoji : existing) {
				teamIdOf(emoji.getName()).ifPresent(id -> mentions.put(id, emoji.getAsMention()));
			}

			long freeSlots = ApplicationEmoji.MAX_APPLICATION_EMOJIS - existing.size();
			for (Team team : teams) {
				if (team.id() == null || mentions.containsKey(team.id())) {
					continue;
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
			ApplicationEmoji emoji = this.jda.createApplicationEmoji(name,
				Icon.from(image, Icon.IconType.fromExtension(extension))).complete();
			log.info("엠블럼 이모지 등록: {} ({})", emoji.getName(), team.tla());
			return Optional.of(emoji.getAsMention());
		} catch (RuntimeException e) {
			log.warn("[{}] 엠블럼 이모지 등록 실패: {}", team.tla(), url, e);
			return Optional.empty();
		}
	}
}
