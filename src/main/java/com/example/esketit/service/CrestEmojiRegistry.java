package com.example.esketit.service;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Icon;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.entities.emoji.RichCustomEmoji;

import com.example.esketit.dto.Team;

import lombok.extern.slf4j.Slf4j;

/**
 * 구단 엠블럼을 알림 채널이 속한 서버의 커스텀 이모지({@code crest_ars} 등)로 관리한다.
 * 이모지가 없으면 봇 권한과 서버 이모지 칸이 허락하는 만큼 엠블럼을 받아 새로 등록한다.
 * 상태를 따로 들고 있지 않고 매번 서버의 이모지 목록을 조회하므로, 관리자가 이모지를 지워도 다시 맞춰진다.
 */
@Slf4j
@Component
public class CrestEmojiRegistry {

	static final String NAME_PREFIX = "crest_";
	/** 디스코드 이모지 이미지 최대 크기 */
	private static final int MAX_ICON_BYTES = 256 * 1024;
	private static final List<String> SUPPORTED_EXTENSIONS = List.of("png", "jpg", "jpeg", "gif", "webp");

	private final JDA jda;
	private final String channelId;
	private final RestClient restClient;

	public CrestEmojiRegistry(JDA jda, @Value("${discord.bot.channel.id}") String channelId) {
		this.jda = jda;
		this.channelId = channelId;
		this.restClient = RestClient.create();
	}

	/**
	 * 팀들의 엠블럼 이모지 멘션을 돌려준다. 실패는 예외로 던지지 않고 로그만 남긴다.
	 * 준비하지 못한 팀은 결과에서 빠지며, 호출하는 쪽은 그 팀을 이모지 없이 표시하면 된다.
	 *
	 * @return 팀 약칭(TLA) → 이모지 멘션 (예: {@code <:crest_ars:123>})
	 */
	public Map<String, String> mentionsFor(Collection<Team> teams) {
		Map<String, String> mentions = new HashMap<>();
		try {
			Guild guild = targetGuild();
			List<RichCustomEmoji> existing = guild.retrieveEmojis().complete();
			for (RichCustomEmoji emoji : existing) {
				if (emoji.getName().startsWith(NAME_PREFIX)) {
					mentions.put(emoji.getName().substring(NAME_PREFIX.length()).toUpperCase(Locale.ROOT), emoji.getAsMention());
				}
			}

			boolean canManage = guild.getSelfMember().hasPermission(Permission.MANAGE_GUILD_EXPRESSIONS);
			long freeSlots = guild.getMaxEmojis() - existing.stream().filter(emoji -> !emoji.isAnimated()).count();
			for (Team team : teams) {
				String tla = team.tla();
				if (tla == null || mentions.containsKey(tla)) {
					continue;
				}
				if (!canManage || freeSlots <= 0) {
					log.warn("엠블럼 이모지를 새로 등록할 수 없습니다: 권한={}, 남은 칸={}", canManage, freeSlots);
					break;
				}
				Optional<String> registered = register(guild, team);
				if (registered.isPresent()) {
					mentions.put(tla, registered.get());
					freeSlots--;
				}
			}
		} catch (RuntimeException e) {
			log.warn("엠블럼 이모지를 준비하지 못했습니다. 이모지 없이 전송합니다.", e);
		}

		Map<String, String> result = new HashMap<>();
		for (Team team : teams) {
			if (team.tla() != null && mentions.containsKey(team.tla())) {
				result.put(team.tla(), mentions.get(team.tla()));
			}
		}
		return Map.copyOf(result);
	}

	private Guild targetGuild() {
		TextChannel channel = this.jda.getTextChannelById(this.channelId);
		if (channel == null) {
			throw new IllegalStateException("봇이 접근할 수 있는 텍스트 채널이 아닙니다: channelId=" + this.channelId);
		}
		return channel.getGuild();
	}

	private Optional<String> register(Guild guild, Team team) {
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
			String name = NAME_PREFIX + team.tla().toLowerCase(Locale.ROOT);
			RichCustomEmoji emoji = guild.createEmoji(name, Icon.from(image, Icon.IconType.fromExtension(extension))).complete();
			log.info("엠블럼 이모지 등록: {}", emoji.getName());
			return Optional.of(emoji.getAsMention());
		} catch (RuntimeException e) {
			log.warn("[{}] 엠블럼 이모지 등록 실패: {}", team.tla(), url, e);
			return Optional.empty();
		}
	}
}
