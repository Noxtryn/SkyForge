package dev.skyforge.forge;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * The item of today for an item of Minecraft 1.8 (the item list names items as 1.8 did: material and damage value) - for the pictures
 * of the forge items ({@code ui.widget.ItemIcon}). From SkyGlass (same author, MIT). No Minecraft in here.
 */
public final class LegacyItems {
	private LegacyItems() {
	}

	private static final String[] COLORS = {"white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan", "purple", "blue", "brown",
			"green", "red", "black"};
	private static final String[] DYES = {"ink_sac", "red_dye", "green_dye", "cocoa_beans", "lapis_lazuli", "purple_dye", "cyan_dye", "light_gray_dye", "gray_dye", "pink_dye",
			"lime_dye", "yellow_dye", "light_blue_dye", "magenta_dye", "orange_dye", "bone_meal"};
	private static final Map<String, String> RENAME = new HashMap<>();

	static {
		String[][] r = {{"WOOD_SWORD", "wooden_sword"}, {"WOOD_AXE", "wooden_axe"}, {"WOOD_PICKAXE", "wooden_pickaxe"}, {"WOOD_SPADE", "wooden_shovel"}, {"WOOD_HOE", "wooden_hoe"},
				{"GOLD_SWORD", "golden_sword"}, {"GOLD_AXE", "golden_axe"}, {"GOLD_PICKAXE", "golden_pickaxe"}, {"GOLD_SPADE", "golden_shovel"}, {"GOLD_HOE", "golden_hoe"},
				{"GOLD_HELMET", "golden_helmet"}, {"GOLD_CHESTPLATE", "golden_chestplate"}, {"GOLD_LEGGINGS", "golden_leggings"}, {"GOLD_BOOTS", "golden_boots"},
				{"IRON_SPADE", "iron_shovel"}, {"STONE_SPADE", "stone_shovel"}, {"DIAMOND_SPADE", "diamond_shovel"}, {"GOLD_BARDING", "golden_horse_armor"},
				{"IRON_BARDING", "iron_horse_armor"}, {"DIAMOND_BARDING", "diamond_horse_armor"}, {"NETHER_STALK", "nether_wart"}, {"SULPHUR", "gunpowder"},
				{"BOOK_AND_QUILL", "writable_book"}, {"EMPTY_MAP", "map"}, {"MAP", "filled_map"}, {"WATCH", "clock"}, {"SNOW_BALL", "snowball"}, {"EXP_BOTTLE", "experience_bottle"},
				{"EYE_OF_ENDER", "ender_eye"}, {"FIREWORK", "firework_rocket"}, {"FIREWORK_CHARGE", "firework_star"}, {"LEASH", "lead"}, {"CARROT_ITEM", "carrot"},
				{"POTATO_ITEM", "potato"}, {"CARROT_STICK", "carrot_on_a_stick"}, {"SEEDS", "wheat_seeds"}, {"MELON", "melon_slice"}, {"MELON_BLOCK", "melon"},
				{"SPECKLED_MELON", "glistering_melon_slice"}, {"RAW_BEEF", "beef"}, {"RAW_CHICKEN", "chicken"}, {"PORK", "porkchop"}, {"GRILLED_PORK", "cooked_porkchop"},
				{"MUSHROOM_SOUP", "mushroom_stew"}, {"HUGE_MUSHROOM_1", "brown_mushroom_block"}, {"HUGE_MUSHROOM_2", "red_mushroom_block"}, {"NETHER_BRICK_ITEM", "nether_brick"},
				{"NETHER_BRICK", "nether_bricks"}, {"QUARTZ_ORE", "nether_quartz_ore"}, {"ENDER_STONE", "end_stone"}, {"WEB", "cobweb"}, {"WORKBENCH", "crafting_table"},
				{"IRON_FENCE", "iron_bars"}, {"THIN_GLASS", "glass_pane"}, {"FENCE", "oak_fence"}, {"FENCE_GATE", "oak_fence_gate"}, {"TRAP_DOOR", "oak_trapdoor"},
				{"WOOD_DOOR", "oak_door"}, {"WOODEN_DOOR", "oak_door"}, {"SIGN", "oak_sign"}, {"BED", "red_bed"}, {"REDSTONE_COMPARATOR", "comparator"}, {"DIODE", "repeater"},
				{"REDSTONE_TORCH_ON", "redstone_torch"}, {"REDSTONE_LAMP_OFF", "redstone_lamp"}, {"PISTON_BASE", "piston"}, {"PISTON_STICKY_BASE", "sticky_piston"},
				{"MYCEL", "mycelium"}, {"WATER_LILY", "lily_pad"}, {"ENCHANTMENT_TABLE", "enchanting_table"}, {"ENDER_PORTAL_FRAME", "end_portal_frame"},
				{"COMMAND", "command_block"}, {"GRASS", "grass_block"}, {"LONG_GRASS", "short_grass"}, {"SMOOTH_BRICK", "stone_bricks"}, {"SMOOTH_STAIRS", "stone_brick_stairs"},
				{"STEP", "stone_slab"}, {"WOOD_STEP", "oak_slab"}, {"COBBLE_WALL", "cobblestone_wall"}, {"BRICK", "bricks"}, {"CLAY_BRICK", "brick"}, {"HARD_CLAY", "terracotta"},
				{"STORAGE_MINECART", "chest_minecart"}, {"POWERED_MINECART", "furnace_minecart"}, {"EXPLOSIVE_MINECART", "tnt_minecart"}, {"BOAT", "oak_boat"},
				{"IRON_PLATE", "heavy_weighted_pressure_plate"}, {"GOLD_PLATE", "light_weighted_pressure_plate"}, {"STONE_PLATE", "stone_pressure_plate"},
				{"WOOD_PLATE", "oak_pressure_plate"}, {"WOOD_BUTTON", "oak_button"}, {"YELLOW_FLOWER", "dandelion"}, {"GOLD_RECORD", "music_disc_13"},
				{"GREEN_RECORD", "music_disc_cat"}, {"RECORD_3", "music_disc_blocks"}, {"RECORD_4", "music_disc_chirp"}, {"RECORD_5", "music_disc_far"},
				{"RECORD_6", "music_disc_mall"}, {"RECORD_7", "music_disc_mellohi"}, {"RECORD_8", "music_disc_stal"}, {"RECORD_9", "music_disc_strad"},
				{"RECORD_10", "music_disc_ward"}, {"RECORD_11", "music_disc_11"}, {"RECORD_12", "music_disc_wait"}, {"SKULL", "skeleton_skull"}, {"MOB_SPAWNER", "spawner"},
				{"CLAY", "clay"}, {"IRON_DOOR_BLOCK", "iron_door"}, {"RABBIT_FOOT", "rabbit_foot"}, {"CAULDRON_ITEM", "cauldron"}, {"BREWING_STAND_ITEM", "brewing_stand"},
				{"FLOWER_POT_ITEM", "flower_pot"}, {"SUGAR_CANE_BLOCK", "sugar_cane"}, {"NETHER_WARTS", "nether_wart"}, {"MONSTER_EGG", "pig_spawn_egg"},
				{"STAINED_CLAY", "terracotta"}, {"ACACIA_DOOR_ITEM", "acacia_door"}, {"BIRCH_DOOR_ITEM", "birch_door"}, {"DARK_OAK_DOOR_ITEM", "dark_oak_door"},
				{"JUNGLE_DOOR_ITEM", "jungle_door"}, {"SPRUCE_DOOR_ITEM", "spruce_door"}, {"WOOD_STAIRS", "oak_stairs"}, {"BIRCH_WOOD_STAIRS", "birch_stairs"},
				{"JUNGLE_WOOD_STAIRS", "jungle_stairs"}, {"SPRUCE_WOOD_STAIRS", "spruce_stairs"}, {"NETHER_FENCE", "nether_brick_fence"}, {"RAILS", "rail"},
				{"FIREBALL", "fire_charge"}};
		for (String[] p : r) RENAME.put(p[0], p[1]);
	}

	/** The item of today for an item of Minecraft 1.8 (name and damage value), or null. */
	public static String modern(String material, int d) {
		if (material == null || material.isEmpty()) return null;
		String m = material.toUpperCase(Locale.ROOT);
		int c = Math.max(0, Math.min(15, d));
		switch (m) {
			case "SKULL_ITEM" -> {
				return switch (d) {
					case 1 -> "wither_skeleton_skull";
					case 2 -> "zombie_head";
					case 3 -> "player_head";
					case 4 -> "creeper_head";
					case 5 -> "dragon_head";
					default -> "skeleton_skull";
				};
			}
			case "INK_SACK" -> {
				return DYES[c];
			}
			case "WOOL" -> {
				return COLORS[c] + "_wool";
			}
			case "STAINED_GLASS" -> {
				return COLORS[c] + "_stained_glass";
			}
			case "STAINED_GLASS_PANE" -> {
				return COLORS[c] + "_stained_glass_pane";
			}
			case "STAINED_CLAY" -> {
				return COLORS[c] + "_terracotta";
			}
			case "CARPET" -> {
				return COLORS[c] + "_carpet";
			}
			case "BANNER" -> {
				return COLORS[15 - c] + "_banner"; // a banner's damage value counts the other way round: 15 is white
			}
			case "LOG" -> {
				return new String[] {"oak_log", "spruce_log", "birch_log", "jungle_log"}[d & 3];
			}
			case "LOG_2" -> {
				return (d & 1) == 0 ? "acacia_log" : "dark_oak_log";
			}
			case "WOOD" -> {
				return new String[] {"oak_planks", "spruce_planks", "birch_planks", "jungle_planks", "acacia_planks", "dark_oak_planks"}[Math.min(5, c)];
			}
			case "SAPLING" -> {
				return new String[] {"oak_sapling", "spruce_sapling", "birch_sapling", "jungle_sapling", "acacia_sapling", "dark_oak_sapling"}[Math.min(5, c)];
			}
			case "LEAVES" -> {
				return new String[] {"oak_leaves", "spruce_leaves", "birch_leaves", "jungle_leaves"}[d & 3];
			}
			case "LEAVES_2" -> {
				return (d & 1) == 0 ? "acacia_leaves" : "dark_oak_leaves";
			}
			case "RAW_FISH" -> {
				return new String[] {"cod", "salmon", "tropical_fish", "pufferfish"}[d & 3];
			}
			case "COOKED_FISH" -> {
				return d == 1 ? "cooked_salmon" : "cooked_cod";
			}
			case "COAL" -> {
				return d == 1 ? "charcoal" : "coal";
			}
			case "RED_ROSE" -> {
				return new String[] {"poppy", "blue_orchid", "allium", "azure_bluet", "red_tulip", "orange_tulip", "white_tulip", "pink_tulip", "oxeye_daisy"}[Math.min(8, c)];
			}
			case "DOUBLE_PLANT" -> {
				return new String[] {"sunflower", "lilac", "tall_grass", "large_fern", "rose_bush", "peony"}[Math.min(5, c)];
			}
			case "SAND" -> {
				return d == 1 ? "red_sand" : "sand";
			}
			case "STONE" -> {
				return new String[] {"stone", "granite", "polished_granite", "diorite", "polished_diorite", "andesite", "polished_andesite"}[Math.min(6, c)];
			}
			case "DIRT" -> {
				return new String[] {"dirt", "coarse_dirt", "podzol"}[Math.min(2, c)];
			}
			case "SPONGE" -> {
				return d == 1 ? "wet_sponge" : "sponge";
			}
			case "PRISMARINE" -> {
				return new String[] {"prismarine", "prismarine_bricks", "dark_prismarine"}[Math.min(2, c)];
			}
			case "SANDSTONE" -> {
				return new String[] {"sandstone", "chiseled_sandstone", "cut_sandstone"}[Math.min(2, c)];
			}
			case "RED_SANDSTONE" -> {
				return new String[] {"red_sandstone", "chiseled_red_sandstone", "cut_red_sandstone"}[Math.min(2, c)];
			}
			case "QUARTZ_BLOCK" -> {
				return new String[] {"quartz_block", "chiseled_quartz_block", "quartz_pillar"}[Math.min(2, c)];
			}
			case "GOLDEN_APPLE" -> {
				return d == 1 ? "enchanted_golden_apple" : "golden_apple";
			}
			case "ANVIL" -> {
				return "anvil";
			}
			default -> {
				String n = RENAME.get(m);
				return n != null ? n : m.toLowerCase(Locale.ROOT);
			}
		}
	}
}
