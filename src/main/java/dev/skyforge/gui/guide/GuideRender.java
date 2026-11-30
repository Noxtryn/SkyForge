package dev.skyforge.gui.guide;

import dev.skyforge.ui.Palette;
import dev.skyforge.util.Guard;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.phys.Vec3;

/**
 * Draws the way into the world once per frame (through GameRendererMixin, while Minecraft collects gizmos): the line up to 96 blocks
 * ahead from where you stand, and at the goal the material, the area and the distance. Nothing is worked out here; the way lies ready
 * in {@link GuideRuntime}.
 */
public final class GuideRender {
	static final double AHEAD = 96;

	private GuideRender() {
	}

	public static void emit() {
		if (!GuideRuntime.on()) return;
		Guard.run(GuideRuntime.GUARD, GuideRender::draw);
	}

	private static void draw() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null) return;
		int accent = 0xFF000000 | (Palette.accent() & 0xFFFFFF);
		float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		Vec3 me = mc.player.getPosition(pt);
		List<Vec3> path = GuideRuntime.path();
		if (GuideRuntime.lineOn() && path.size() >= 2) {
			int start = 0;
			double bd = Double.MAX_VALUE;
			for (int i = 0; i < path.size(); i += 4) {
				double d = path.get(i).distanceToSqr(me);
				if (d < bd) {
					bd = d;
					start = i;
				}
			}
			double walked = 0;
			for (int k = start; k + 1 < path.size() && walked < AHEAD; k++) {
				Vec3 a = path.get(k), b = path.get(k + 1);
				Gizmos.line(a.add(0, 0.1, 0), b.add(0, 0.1, 0), accent, 5f);
				walked += a.distanceTo(b);
			}
		}
		Vec3 t = GuideRuntime.goal();
		if (t != null) {
			Gizmos.billboardText(GuideRuntime.goalName() + " (" + Math.round(me.distanceTo(t)) + "m)", t.add(0, 2.2, 0),
					TextGizmo.Style.forColorAndCentered(accent).withScale(0.6f)).setAlwaysOnTop();
		}
	}
}
