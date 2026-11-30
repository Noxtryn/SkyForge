package dev.skyforge.gui.page;

import dev.skyforge.gui.DashboardPage;
import dev.skyforge.ui.widget.Ctx;
import dev.skyforge.ui.widget.EmptyState;

/** A placeholder for pages whose content comes in a later phase. */
public final class ComingSoonPage extends Page {
	private final DashboardPage page;
	private final EmptyState empty;

	public ComingSoonPage(Ctx ctx, DashboardPage page) {
		super(ctx);
		this.page = page;
		empty = add(new EmptyState(page.icon, page.label + " is on its way", text(page), null));
	}

	private static String text(DashboardPage p) {
		return switch (p) {
			case FORGE -> "Your forge slots: what runs, when it is ready, and what to put in next.";
			case MATERIALS -> "Everything you have from your sacks, storage and inventory, against what the plan still needs.";
			case TASKS -> "Your day, planned for you: what to forge, craft and collect, in the order that saves the most time.";
			case PROFILE -> "What SkyForge read about your SkyBlock profile: forge slots, Heart of the Mountain, Ironman.";
			case HUD -> "A small card in the game: your forge slots and the next step.";
			default -> "Coming in a later version.";
		};

	}

	@Override
	public String subtitle() {
		return "Coming soon";
	}

	@Override
	protected void layout() {
		empty.bounds(b);
		contentHeight = 0; // fills the main window
	}
}
