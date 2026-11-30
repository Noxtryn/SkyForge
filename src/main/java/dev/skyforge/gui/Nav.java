package dev.skyforge.gui;

/** Navigation im Dashboard mit Verlauf (Zurück: Knopf, Maus-Zurück-Taste, Alt+Links). */
public interface Nav {
	/** Öffnet eine Seite; {@code arg} e.g. the item ID for the item page. Die aktuelle Seite kommt in den Verlauf. */
	void open(DashboardPage page, String arg);

	/** Eine Seite zurück. False, wenn der Verlauf leer ist. */
	boolean back();
}
