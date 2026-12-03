package com.example.esketit.service;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import javax.imageio.ImageIO;

import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import com.example.esketit.common.constants.League;
import com.example.esketit.common.http.HttpTimeouts;

import lombok.extern.slf4j.Slf4j;

/**
 * 리그 엠블럼을 흰 배경 위에 올린 PNG로 만든다.
 * 원본은 투명 배경의 어두운 색이라 디스코드 어두운 테마에서 거의 보이지 않기 때문이다.
 */
@Slf4j
@Component
public class LeagueEmblemProvider {

	private static final int SIZE = 256;
	private static final int PADDING = 28;
	private static final int CORNER = 48;

	private final RestClient restClient = RestClient.builder().requestFactory(HttpTimeouts.requestFactory()).build();
	private final Map<League, byte[]> cache = new ConcurrentHashMap<>();

	/**
	 * 흰 배경 엠블럼 PNG를 돌려준다. 받아오거나 변환하지 못하면 로그를 남기고 빈 값을 돌려준다.
	 *
	 * @return PNG 바이트의 복사본
	 */
	public Optional<byte[]> emblemOnWhite(League league) {
		byte[] cached = this.cache.get(league);
		if (cached == null) {
			cached = render(league);
			if (cached == null) {
				return Optional.empty();
			}
			this.cache.put(league, cached);
		}
		return Optional.of(cached.clone());
	}

	private byte[] render(League league) {
		try {
			byte[] source = this.restClient.get().uri(league.getEmblemUrl()).retrieve().body(byte[].class);
			BufferedImage emblem = source == null ? null : ImageIO.read(new ByteArrayInputStream(source));
			if (emblem == null) {
				log.warn("[{}] 엠블럼을 이미지로 읽지 못했습니다: {}", league.getName(), league.getEmblemUrl());
				return null;
			}

			BufferedImage canvas = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
			Graphics2D graphics = canvas.createGraphics();
			try {
				graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
				graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
				graphics.setColor(Color.WHITE);
				graphics.fill(new RoundRectangle2D.Float(0, 0, SIZE, SIZE, CORNER, CORNER));

				int box = SIZE - PADDING * 2;
				double scale = Math.min((double) box / emblem.getWidth(), (double) box / emblem.getHeight());
				int width = (int) Math.round(emblem.getWidth() * scale);
				int height = (int) Math.round(emblem.getHeight() * scale);
				graphics.drawImage(emblem, (SIZE - width) / 2, (SIZE - height) / 2, width, height, null);
			} finally {
				graphics.dispose();
			}

			ByteArrayOutputStream out = new ByteArrayOutputStream();
			ImageIO.write(canvas, "png", out);
			return out.toByteArray();
		} catch (IOException | RuntimeException e) {
			log.warn("[{}] 엠블럼 이미지를 준비하지 못했습니다. 엠블럼 없이 전송합니다.", league.getName(), e);
			return null;
		}
	}
}
