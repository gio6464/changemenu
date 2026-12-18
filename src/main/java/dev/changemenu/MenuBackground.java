package dev.changemenu;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.texture.TextureManager;
import net.minecraft.util.Identifier;
import org.w3c.dom.Node;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.metadata.IIOMetadataNode;
import javax.imageio.stream.ImageInputStream;
import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Loads a PNG/JPG/GIF into GPU textures and draws it as the title-screen background (animated for GIFs). */
public final class MenuBackground {
	private static final int MAX_FRAMES = 500;
	private static final int MAX_W = 1920, MAX_H = 1080;      // static images
	private static final int MAX_GIF_W = 1280, MAX_GIF_H = 720; // gif frames (memory)

	private static final List<Identifier> ids = new ArrayList<>();
	private static int[] delays = new int[0];
	private static int totalMs = 0, imgW = 0, imgH = 0, generation = 0;

	private MenuBackground() {}

	public static boolean isActive() {
		return !ids.isEmpty();
	}

	public static void clear() {
		TextureManager tm = MinecraftClient.getInstance().getTextureManager();
		for (Identifier id : ids) tm.destroyTexture(id);
		ids.clear();
		delays = new int[0];
		totalMs = 0;
	}

	/** Loads the file. On failure the current picture is left untouched. */
	public static void load(Path file) throws Exception {
		String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
		boolean gif = name.endsWith(".gif");
		int gen = ++generation;
		List<Identifier> newIds = new ArrayList<>();
		List<Integer> newDelays = new ArrayList<>();
		int[] size = new int[2];
		TextureManager tm = MinecraftClient.getInstance().getTextureManager();

		try {
			if (gif) {
				readGif(file, (frame, delay) -> addFrame(tm, gen, frame, delay, newIds, newDelays, size, true));
			} else {
				BufferedImage img = ImageIO.read(file.toFile());
				if (img == null) throw new IOException("Unsupported image format");
				addFrame(tm, gen, img, 1000, newIds, newDelays, size, false);
			}
			if (newIds.isEmpty()) throw new IOException("Image has no frames");
		} catch (Exception e) {
			for (Identifier id : newIds) tm.destroyTexture(id);
			throw e;
		}

		clear();
		ids.addAll(newIds);
		delays = newDelays.stream().mapToInt(Integer::intValue).toArray();
		totalMs = 0;
		for (int d : delays) totalMs += d;
		imgW = size[0];
		imgH = size[1];
	}

	private interface FrameSink { void accept(BufferedImage frame, int delayMs) throws IOException; }

	private static void addFrame(TextureManager tm, int gen, BufferedImage src, int delay,
	                             List<Identifier> outIds, List<Integer> outDelays, int[] size, boolean gif) {
		BufferedImage img = fit(src, gif ? MAX_GIF_W : MAX_W, gif ? MAX_GIF_H : MAX_H);
		int w = img.getWidth(), h = img.getHeight();
		size[0] = w;
		size[1] = h;
		int[] px = img.getRGB(0, 0, w, h, null, 0, w);

		NativeImage ni = new NativeImage(NativeImage.Format.RGBA, w, h, false);
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) ni.setColorArgb(x, y, px[y * w + x]);
		}
		int index = outIds.size();
		Identifier id = Identifier.of(ChangeMenuMod.MOD_ID, "bg/" + gen + "_" + index);
		tm.registerTexture(id, new NativeImageBackedTexture(() -> "changemenu_bg_" + gen + "_" + index, ni));
		outIds.add(id);
		outDelays.add(delay);
	}

	/** Scales down (never up) to fit inside maxW x maxH and converts to ARGB. */
	private static BufferedImage fit(BufferedImage src, int maxW, int maxH) {
		double scale = Math.min(1.0, Math.min((double) maxW / src.getWidth(), (double) maxH / src.getHeight()));
		int w = Math.max(1, (int) Math.round(src.getWidth() * scale));
		int h = Math.max(1, (int) Math.round(src.getHeight() * scale));
		if (scale == 1.0 && src.getType() == BufferedImage.TYPE_INT_ARGB) return src;
		BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = out.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		g.drawImage(src, 0, 0, w, h, null);
		g.dispose();
		return out;
	}

	// ---- GIF decoding (handles frame offsets, transparency and disposal methods) ----

	private static void readGif(Path file, FrameSink sink) throws IOException {
		ImageReader reader = ImageIO.getImageReadersByFormatName("gif").next();
		try (ImageInputStream in = ImageIO.createImageInputStream(file.toFile())) {
			reader.setInput(in, false);
			int count = Math.min(reader.getNumImages(true), MAX_FRAMES);

			int cw = 0, ch = 0;
			try {
				IIOMetadataNode root = (IIOMetadataNode) reader.getStreamMetadata().getAsTree("javax_imageio_gif_stream_1.0");
				IIOMetadataNode lsd = child(root, "LogicalScreenDescriptor");
				if (lsd != null) {
					cw = Integer.parseInt(lsd.getAttribute("logicalScreenWidth"));
					ch = Integer.parseInt(lsd.getAttribute("logicalScreenHeight"));
				}
			} catch (Exception ignored) {}
			if (cw <= 0 || ch <= 0) {
				BufferedImage first = reader.read(0);
				cw = first.getWidth();
				ch = first.getHeight();
			}

			BufferedImage canvas = new BufferedImage(cw, ch, BufferedImage.TYPE_INT_ARGB);
			BufferedImage previous = null;
			String prevDisposal = "none";
			int pl = 0, pt = 0, pw = 0, ph = 0;

			for (int i = 0; i < count; i++) {
				BufferedImage frame = reader.read(i);
				IIOMetadataNode root = (IIOMetadataNode) reader.getImageMetadata(i).getAsTree("javax_imageio_gif_image_1.0");
				IIOMetadataNode desc = child(root, "ImageDescriptor");
				IIOMetadataNode gce = child(root, "GraphicControlExtension");

				int left = desc != null ? Integer.parseInt(desc.getAttribute("imageLeftPosition")) : 0;
				int top = desc != null ? Integer.parseInt(desc.getAttribute("imageTopPosition")) : 0;
				int delayCs = gce != null ? Integer.parseInt(gce.getAttribute("delayTime")) : 10;
				String disposal = gce != null ? gce.getAttribute("disposalMethod") : "none";
				int delayMs = delayCs <= 1 ? 100 : delayCs * 10; // browsers treat 0/1 cs as 100 ms

				// apply the previous frame's disposal
				if (prevDisposal.equals("restoreToBackgroundColor")) {
					Graphics2D g = canvas.createGraphics();
					g.setComposite(AlphaComposite.Clear);
					g.fillRect(pl, pt, pw, ph);
					g.dispose();
				} else if (prevDisposal.equals("restoreToPrevious") && previous != null) {
					canvas = copy(previous);
				}
				if (disposal.equals("restoreToPrevious")) previous = copy(canvas);

				Graphics2D g = canvas.createGraphics();
				g.drawImage(frame, left, top, null);
				g.dispose();

				sink.accept(copy(canvas), delayMs);

				prevDisposal = disposal;
				pl = left; pt = top; pw = frame.getWidth(); ph = frame.getHeight();
			}
		} finally {
			reader.dispose();
		}
	}

	private static BufferedImage copy(BufferedImage src) {
		BufferedImage out = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = out.createGraphics();
		g.setComposite(AlphaComposite.Src);
		g.drawImage(src, 0, 0, null);
		g.dispose();
		return out;
	}

	private static IIOMetadataNode child(IIOMetadataNode root, String name) {
		for (Node n = root.getFirstChild(); n != null; n = n.getNextSibling()) {
			if (n.getNodeName().equalsIgnoreCase(name)) return (IIOMetadataNode) n;
		}
		return null;
	}

	// ---- Drawing ----

	public static void render(DrawContext context, int width, int height) {
		if (ids.isEmpty()) return;

		int frame = 0;
		if (ids.size() > 1 && totalMs > 0) {
			long t = System.currentTimeMillis() % totalMs;
			while (frame < delays.length - 1 && t >= delays[frame]) {
				t -= delays[frame];
				frame++;
			}
		}

		// "cover" scaling: fill the screen, crop the overflow, keep aspect ratio
		float scale = Math.max((float) width / imgW, (float) height / imgH);
		int regionW = Math.min(imgW, Math.round(width / scale));
		int regionH = Math.min(imgH, Math.round(height / scale));
		float u = (imgW - regionW) / 2f;
		float v = (imgH - regionH) / 2f;

		context.drawTexture(RenderPipelines.GUI_TEXTURED, ids.get(frame), 0, 0, u, v, width, height,
			regionW, regionH, imgW, imgH);
	}
}
