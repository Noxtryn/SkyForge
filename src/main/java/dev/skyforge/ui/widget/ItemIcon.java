package dev.skyforge.ui.widget;

import com.google.common.collect.ImmutableMultimap;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import dev.skyforge.forge.ForgeItem;
import dev.skyforge.forge.ItemLooks;
import dev.skyforge.forge.LegacyItems;
import dev.skyforge.ui.Argb;
import dev.skyforge.ui.Icon;
import dev.skyforge.ui.Palette;
import dev.skyforge.ui.Rect;
import dev.skyforge.ui.Typo;
import dev.skyforge.util.Guard;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.ResolvableProfile;

/**
 * Draws a forge item with its picture at any size (like {@link ShardIcon}): the item of today for the 1.8 material of the item list
 * ({@code forge.LegacyItems}), a head with its skin, glint and leather colour. The stack is built on first drawing and kept per item
 * (never in static fields at start: "Components not bound yet"). While a skin loads or a picture is missing: a tile in the colour of
 * the item's rarity with its first letter.
 */
public class ItemIcon extends Widget {
	private static final String GUARD = "item-icons";
	private static final Map<String, Entry> CACHE = new HashMap<>();

	private record Entry(ItemStack stack, CompletableFuture<?> skin) {
		boolean ready() {
			return stack != null && !stack.isEmpty() && (skin == null || (skin.isDone() && !skin.isCompletedExceptionally() && present()));
		}

		private boolean present() {
			Object v = skin.getNow(null);
			return !(v instanceof java.util.Optional<?> o) || o.isPresent();
		}
	}

	public ForgeItem item;

	public ItemIcon(ForgeItem item) {
		this.item = item;
		if (item != null) tooltip = item.name();
	}

	@Override
	public int preferredWidth() {
		return 16;
	}

	@Override
	public int preferredHeight() {
		return 16;
	}

	@Override
	public boolean interactive() {
		return tooltip != null;
	}

	@Override
	public void render(Ctx x) {
		draw(x, item, b);
	}

	/** The item's picture in {@code r} (square is best). Also without a widget (lists, rows, the plan tree). */
	public static void draw(Ctx x, ForgeItem item, Rect r) {
		if (item == null || r.empty()) return;
		int size = Math.min(r.w(), r.h());
		float px = r.x() + (r.w() - size) / 2f, py = r.y() + (r.h() - size) / 2f;
		Entry e = Guard.disabled(GUARD) ? null : entry(item.id());
		if (e != null && e.ready()) {
			try {
				x.c.item(e.stack(), px, py, size);
				return;
			} catch (Throwable t) {
				Guard.fail(GUARD, t);
			}
		}
		placeholder(x, item, px, py, size);
	}

	/** A tile in the colour of the rarity with the first letter (loading or missing). */
	private static void placeholder(Ctx x, ForgeItem item, float px, float py, int size) {
		int c = tierColor(item.tier());
		x.c.round(px, py, size, size, Math.max(2, size / 5f), Argb.fade(c, 0.28f));
		x.c.outline(px, py, size, size, Math.max(2, size / 5f), x.c.hair(), Argb.fade(c, 0.6f));
		if (size >= 14 && !item.name().isEmpty()) {
			String l = item.name().substring(0, 1);
			int w = Typo.width(l, Typo.Role.BODY);
			x.c.text(l, Math.round(px + (size - w) / 2f), Math.round(py + (size - 7) / 2f), Typo.Role.BODY, c);
		} else {
			x.c.icon(Icon.SHARD, px + (size - 9) / 2f, py + (size - 9) / 2f, 1, c);
		}
	}

	/** The colour of a rarity ("LEGENDARY"); the theme's colours for the five shard rarities, the game's for the rest. */
	public static int tierColor(String tier) {
		return switch (tier == null ? "" : tier) {
			case "UNCOMMON" -> Palette.Rarity.UNCOMMON.color();
			case "RARE" -> Palette.Rarity.RARE.color();
			case "EPIC" -> Palette.Rarity.EPIC.color();
			case "LEGENDARY" -> Palette.Rarity.LEGENDARY.color();
			case "MYTHIC" -> 0xFFFF55FF;
			case "DIVINE" -> 0xFF55FFFF;
			case "SPECIAL", "VERY_SPECIAL" -> 0xFFFF5555;
			default -> Palette.Rarity.COMMON.color();
		};
	}

	private static Entry entry(String id) {
		Entry e = CACHE.get(id);
		if (e != null) return e;
		if (!componentsReady()) return new Entry(null, null); // the title screen: try again later, not off for the session
		try {
			e = build(id);
		} catch (Throwable t) {
			Guard.fail(GUARD, t);
			e = new Entry(null, null);
		}
		CACHE.put(id, e);
		return e;
	}

	private static boolean componentsReady() {
		try {
			Items.PLAYER_HEAD.components();
			return true;
		} catch (RuntimeException e) {
			return false;
		}
	}

	private static Entry build(String id) {
		ItemLooks.Look look = ItemLooks.of(id);
		if (look == null) return new Entry(null, null);
		if (!look.skin().isEmpty() && (look.material().equals("SKULL_ITEM") || look.material().isEmpty())) {
			String value = Base64.getEncoder().encodeToString(("{\"textures\":{\"SKIN\":{\"url\":\"http://textures.minecraft.net/texture/" + look.skin() + "\"}}}")
					.getBytes(StandardCharsets.UTF_8));
			PropertyMap props = new PropertyMap(ImmutableMultimap.of("textures", new Property("textures", value)));
			GameProfile gp = new GameProfile(UUID.nameUUIDFromBytes(id.getBytes(StandardCharsets.UTF_8)), "SkyForgeItem", props);
			ResolvableProfile profile = ResolvableProfile.createResolved(gp);
			ItemStack stack = new ItemStack(Items.PLAYER_HEAD);
			stack.set(DataComponents.PROFILE, profile);
			CompletableFuture<?> skin = Minecraft.getInstance().playerSkinRenderCache().lookup(profile);
			return new Entry(stack, skin);
		}
		String name = LegacyItems.modern(look.material(), look.durability());
		Identifier key = name == null ? null : Identifier.withDefaultNamespace(name);
		if (key == null || !BuiltInRegistries.ITEM.containsKey(key)) return new Entry(null, null);
		ItemStack st = new ItemStack(BuiltInRegistries.ITEM.getValue(key));
		if (look.glow()) st.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
		if (look.color() >= 0 && look.material().startsWith("LEATHER_")) st.set(DataComponents.DYED_COLOR, new DyedItemColor(look.color()));
		return new Entry(st, null);
	}
}
