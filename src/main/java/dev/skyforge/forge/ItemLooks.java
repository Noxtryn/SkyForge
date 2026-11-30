package dev.skyforge.forge;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.GZIPInputStream;

/**
 * What an item looks like, for its picture: the Minecraft material, damage, a head's skin, glint, leather colour, and its rarity
 * ({@code assets/skyforge/data/sbrepo_items.tsv.gz} from SkyblockRepo, MIT, licence beside it; the same table SkyGlass uses). No
 * Minecraft in here - the widget that draws the picture builds the item from this ({@code ui.widget.ItemIcon}, phase 3).
 */
public final class ItemLooks {
	private ItemLooks() {
	}

	/** {@code skin} is the texture hash of a head ("" for none), {@code color} 0xRRGGBB or -1. */
	public record Look(String material, int durability, String skin, boolean glow, int color, String tier, String name) {
	}

	private static volatile Map<String, Look> looks;

	public static Look of(String id) {
		Map<String, Look> m = looks;
		if (m == null) m = load();
		return id == null ? null : m.get(id.replace('-', ':'));
	}

	/** The rarity of an item ("LEGENDARY"), "" when unknown. */
	public static String tier(String id) {
		Look l = of(id);
		return l == null ? "" : l.tier();
	}

	private static synchronized Map<String, Look> load() {
		if (looks != null) return looks;
		Map<String, Look> m = new HashMap<>();
		try (InputStream raw = ItemLooks.class.getResourceAsStream("/assets/skyforge/data/sbrepo_items.tsv.gz")) {
			if (raw != null) {
				BufferedReader r = new BufferedReader(new InputStreamReader(new GZIPInputStream(raw), StandardCharsets.UTF_8));
				for (String line; (line = r.readLine()) != null;) {
					String[] p = line.split("\t", -1);
					if (p.length < 8) continue;
					int dur = 0, col = -1;
					try {
						dur = Integer.parseInt(p[2]);
					} catch (NumberFormatException ignored) {
					}
					if (!p[5].isEmpty()) col = rgb(p[5]);
					m.putIfAbsent(p[0], new Look(p[1], dur, p[3], p[4].equals("1"), col, p[6], p[7]));
				}
			}
		} catch (Exception e) {
			// no pictures: tiles show the item's first letter
		}
		looks = m;
		return m;
	}

	private static int rgb(String s) {
		try {
			String[] c = s.split(",");
			return (Integer.parseInt(c[0].strip()) << 16) | (Integer.parseInt(c[1].strip()) << 8) | Integer.parseInt(c[2].strip());
		} catch (Exception e) {
			return -1;
		}
	}
}
