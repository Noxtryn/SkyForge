package dev.skyforge.gui.page;

import dev.skyforge.forge.ForgeItem;
import java.util.Locale;

/** Numbers and times of the forge pages, said one way everywhere. */
public final class ForgeFmt {
	private ForgeFmt() {
	}

	/** "6h", "1d 12h", "45m", "30s". */
	public static String duration(long seconds) {
		if (seconds <= 0) return "0s";
		long d = seconds / 86_400, h = seconds / 3600 % 24, m = seconds / 60 % 60, s = seconds % 60;
		if (d > 0) return d + "d" + (h > 0 ? " " + h + "h" : "");
		if (h > 0) return h + "h" + (m > 0 ? " " + m + "m" : "");
		if (m > 0) return m + "m";
		return s + "s";
	}

	/** "12,400", "1.2M" for big ones. */
	public static String amount(long n) {
		if (n >= 10_000_000) return String.format(Locale.ROOT, "%.1fM", n / 1_000_000.0);
		return String.format(Locale.ROOT, "%,d", n);
	}

	/** What an item is in a few words: "Forge · 6h", "Crafting", "Material". */
	public static String kind(ForgeItem it) {
		if (it.raw()) return "Material";
		if (it.forged()) return "Forge · " + duration(it.seconds());
		return "Crafting";
	}

	/** "Epic", "Legendary" ... ("" when unknown). */
	public static String tier(String t) {
		if (t == null || t.isEmpty()) return "";
		String l = t.replace('_', ' ').toLowerCase(Locale.ROOT);
		return Character.toUpperCase(l.charAt(0)) + l.substring(1);
	}

	/** "15 %", "15.5 %". */
	public static String pct(double v) {
		return (Math.abs(v - Math.rint(v)) < 0.05 ? String.valueOf(Math.round(v)) : String.format(java.util.Locale.ROOT, "%.1f", v)) + " %";
	}

	/** A clock time from now on: "14:20", "tomorrow 09:00", "Tue 14:20", "3 Dec 14:20". */
	public static String when(long ms) {
		java.time.ZoneId z = java.time.ZoneId.systemDefault();
		java.time.LocalDateTime t = java.time.LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(ms), z);
		java.time.LocalDate today = java.time.LocalDate.now(z);
		String hm = String.format(java.util.Locale.ROOT, "%02d:%02d", t.getHour(), t.getMinute());
		long days = java.time.temporal.ChronoUnit.DAYS.between(today, t.toLocalDate());
		if (days == 0) return hm;
		if (days == 1) return "tomorrow " + hm;
		if (days > 1 && days < 7) return t.getDayOfWeek().getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.ENGLISH) + " " + hm;
		return t.getDayOfMonth() + " " + t.getMonth().getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.ENGLISH) + " " + hm;
	}
}
