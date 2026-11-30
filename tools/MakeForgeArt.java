import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.MultipleGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.GeneralPath;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.io.File;

/**
 * Draws SkyForge's own logo into art/logo.png (1024 x 1024): a white anvil on dark glass with a warm forge glow and a few sparks.
 * Our own drawing, MIT like the mod. Then run tools/MakeLogo.java for the icon and the dashboard sizes.
 * Call from the project folder:   java tools/MakeForgeArt.java
 */
public class MakeForgeArt {
	public static void main(String[] args) throws Exception {
		int s = 1024;
		BufferedImage img = new BufferedImage(s, s, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = img.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);

		// background: deep blue glass, top lighter
		g.setPaint(new GradientPaint(0, 0, new Color(0x1F2A44), 0, s, new Color(0x0B0F1C)));
		g.fillRect(0, 0, s, s);
		// the forge glow from below
		g.setPaint(new RadialGradientPaint(new Point2D.Float(s / 2f, s * 0.80f), s * 0.62f, new float[] {0f, 0.45f, 1f},
				new Color[] {new Color(255, 140, 50, 210), new Color(230, 80, 30, 90), new Color(0, 0, 0, 0)},
				MultipleGradientPaint.CycleMethod.NO_CYCLE));
		g.fillRect(0, 0, s, s);

		// the anvil
		GeneralPath a = new GeneralPath();
		float cx = s / 2f;
		a.moveTo(cx - 330, 360);            // horn tip (left)
		a.curveTo(cx - 250, 345, cx - 210, 330, cx - 190, 330);
		a.lineTo(cx + 300, 330);            // top face
		a.lineTo(cx + 300, 450);
		a.lineTo(cx + 150, 450);
		a.curveTo(cx + 95, 470, cx + 80, 540, cx + 95, 600); // waist right
		a.lineTo(cx + 210, 640);
		a.lineTo(cx + 230, 720);            // foot right
		a.lineTo(cx - 230, 720);
		a.lineTo(cx - 210, 640);
		a.lineTo(cx - 95, 600);
		a.curveTo(cx - 80, 540, cx - 95, 470, cx - 150, 450); // waist left
		a.lineTo(cx - 190, 450);
		a.curveTo(cx - 240, 440, cx - 300, 400, cx - 330, 360);
		a.closePath();
		// soft shadow
		g.translate(0, 18);
		g.setColor(new Color(0, 0, 0, 90));
		g.fill(a);
		g.translate(0, -18);
		g.setPaint(new GradientPaint(0, 330, new Color(0xFFFFFF), 0, 720, new Color(0xC9D3E6)));
		g.fill(a);
		// hot edge on the top face
		g.setPaint(new GradientPaint(cx - 190, 0, new Color(255, 170, 80, 0), cx + 300, 0, new Color(255, 150, 60, 230)));
		g.setStroke(new BasicStroke(14, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
		g.drawLine((int) (cx - 150), 336, (int) (cx + 292), 336);

		// sparks
		float[][] sp = {{cx + 70, 250, 26}, {cx + 170, 200, 18}, {cx - 20, 190, 14}, {cx + 250, 270, 12}, {cx + 120, 130, 10}};
		for (float[] p : sp) {
			g.setPaint(new RadialGradientPaint(new Point2D.Float(p[0], p[1]), p[2] * 2.6f, new float[] {0f, 0.35f, 1f},
					new Color[] {new Color(255, 236, 190, 255), new Color(255, 160, 60, 170), new Color(255, 120, 40, 0)},
					MultipleGradientPaint.CycleMethod.NO_CYCLE));
			g.fill(new Ellipse2D.Float(p[0] - p[2] * 2.6f, p[1] - p[2] * 2.6f, p[2] * 5.2f, p[2] * 5.2f));
		}
		g.dispose();
		File f = new File("art/logo.png");
		f.getParentFile().mkdirs();
		ImageIO.write(img, "png", f);
		System.out.println("art/logo.png " + s + "x" + s);
	}
}
