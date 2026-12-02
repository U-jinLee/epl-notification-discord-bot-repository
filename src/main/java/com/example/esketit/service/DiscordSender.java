package com.example.esketit.service;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;

import lombok.extern.slf4j.Slf4j;

/**
 * DiscordSender는 Discord 채널에 임베드 메시지를 전송하는 서비스입니다.
 */
@Slf4j
@Component
public class DiscordSender {

	private static final String FOOTER = "Made by JINJIN";

	private final JDA jda;
	private final String channelId;

	public DiscordSender(JDA jda, @Value("${discord.bot.channel.id}") String channelId) {
		this.jda = jda;
		this.channelId = channelId;
	}

	/**
	 * 필드로 구성된 임베드 메시지를 설정된 채널로 전송한다.
	 * 전송은 비동기로 이루어지며 성공/실패는 로그로 남긴다.
	 *
	 * @param thumbnailUrl 썸네일 이미지 URL, 없으면 {@code null}
	 * @throws IllegalArgumentException 임베드가 디스코드 제한(필드 25개, 필드 값 1024자 등)을 넘을 때
	 */
	public void sendEmbed(String title, int color, String thumbnailUrl, List<EmbedField> fields) {
		TextChannel channel = this.jda.getTextChannelById(this.channelId);
		if (channel == null) {
			log.error("TextChannel not found for channelId={}", this.channelId);
			return;
		}

		EmbedBuilder embed = new EmbedBuilder()
			.setTitle(title)
			.setColor(color)
			.setThumbnail(thumbnailUrl)
			.setFooter(FOOTER);
		for (EmbedField field : fields) {
			embed.addField(field.name(), field.value(), field.inline());
		}

		channel.sendMessageEmbeds(embed.build()).queue(
			success -> log.info("Embed sent: {}", title),
			error -> log.error("Failed to send embed: {}", title, error)
		);
	}

	public record EmbedField(String name, String value, boolean inline) {
	}
}
