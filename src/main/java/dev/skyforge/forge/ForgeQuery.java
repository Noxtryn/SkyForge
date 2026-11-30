package dev.skyforge.forge;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Search, filters and order of the items page - like {@code ShardQuery}: a word finds names, IDs and aliases (letters and digits only,
 * so "dr-x655", "DRX655" and "Titanium Drill DR-X655" meet; initials "dd" = Divan's Drill); the filters are groups, forge or crafting,
 * favourites. Pure Java, tested.
 */
public final class ForgeQuery {
	public enum Sort {
		NAME("Name"), TIME("Forge time"), DEPTH("Steps");

		public final String label;

		Sort(String label) {
			this.label = label;
		}
	}

	public enum Kind {
		ANY, FORGE, CRAFT, RAW
	}

	public String text = "";
	public final Set<Group> groups = EnumSet.noneOf(Group.class);
	public Kind kind = Kind.ANY;
	public boolean favoritesOnly;
	public Sort sort = Sort.NAME;

	public boolean hasFilters() {
		return !groups.isEmpty() || kind != Kind.ANY || favoritesOnly;
	}

	public void clearFilters() {
		groups.clear();
		kind = Kind.ANY;
		favoritesOnly = false;
	}

	/** The items that fit, in the chosen order; the best text match first when there is a text. */
	public List<ForgeItem> run(ForgeCatalog c, Set<String> favorites) {
		List<ForgeItem> out = new ArrayList<>();
		String q = key(text);
		for (ForgeItem it : c.all()) if (matches(c, it, q, favorites)) out.add(it);
		Comparator<ForgeItem> order = comparator(sort);
		if (!q.isEmpty()) order = Comparator.comparingInt((ForgeItem it) -> -score(c, it, q)).thenComparing(order);
		out.sort(order);
		return out;
	}

	/** The best items for a word (the search box, the assistant): at most {@code max}. */
	public static List<ForgeItem> search(ForgeCatalog c, String word, int max) {
		ForgeQuery q = new ForgeQuery();
		q.text = word == null ? "" : word;
		List<ForgeItem> r = q.run(c, Set.of());
		return r.size() > max ? r.subList(0, max) : r;
	}

	private boolean matches(ForgeCatalog c, ForgeItem it, String q, Set<String> favorites) {
		if (favoritesOnly && (favorites == null || !favorites.contains(it.id()))) return false;
		if (!groups.isEmpty() && !groups.contains(it.group())) return false;
		switch (kind) {
			case FORGE -> {
				if (!it.forged()) return false;
			}
			case CRAFT -> {
				if (it.raw() || it.forged()) return false;
			}
			case RAW -> {
				if (!it.raw()) return false;
			}
			default -> {
			}
		}
		return q.isEmpty() || score(c, it, q) > 0;
	}

	/** How well a text fits an item: 0 not at all; an alias or the whole name most, a start of the name more than a part in it. */
	public static int score(ForgeCatalog c, ForgeItem it, String q) {
		String name = key(it.name()), id = key(it.id());
		String alias = c.alias(q.length() > 0 ? q : null);
		if (alias != null && alias.equals(it.id())) return 1000;
		if (name.equals(q) || id.equals(q)) return 900;
		if (name.startsWith(q)) return 700;
		if (name.contains(q) || id.contains(q)) return 500;
		if (q.length() >= 2 && initials(it.name()).startsWith(q)) return 300;
		return 0;
	}

	/** Letters and digits only, lower case: "Titanium Drill DR-X655" -> "titaniumdrilldrx655". */
	public static String key(String s) {
		if (s == null) return "";
		StringBuilder b = new StringBuilder(s.length());
		for (int i = 0; i < s.length(); i++) {
			char ch = Character.toLowerCase(s.charAt(i));
			if (ch >= 'a' && ch <= 'z' || ch >= '0' && ch <= '9') b.append(ch);
		}
		return b.toString();
	}

	private static String initials(String name) {
		StringBuilder b = new StringBuilder();
		for (String w : name.toLowerCase(Locale.ROOT).split("[^a-z0-9]+")) if (!w.isEmpty()) b.append(w.charAt(0));
		return b.toString();
	}

	public static Comparator<ForgeItem> comparator(Sort sort) {
		Comparator<ForgeItem> byName = Comparator.comparing(ForgeItem::name, String.CASE_INSENSITIVE_ORDER);
		return switch (sort) {
			case TIME -> Comparator.comparingLong((ForgeItem it) -> -it.seconds()).thenComparing(byName);
			case DEPTH -> Comparator.comparingInt((ForgeItem it) -> -it.depth()).thenComparing(byName);
			default -> byName;
		};
	}
}
