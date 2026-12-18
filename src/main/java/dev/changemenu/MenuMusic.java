package dev.changemenu;

import net.minecraft.client.MinecraftClient;
import net.minecraft.sound.SoundCategory;
import org.lwjgl.stb.STBVorbis;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.nio.ShortBuffer;
import java.nio.file.Path;
import java.util.Locale;

/** Plays the user's audio file on a loop while no world is loaded (i.e. on the main menu). */
public final class MenuMusic {
	private static Clip clip;
	private static FloatControl gain;

	private MenuMusic() {}

	public static void clear() {
		if (clip != null) {
			clip.stop();
			clip.close();
		}
		clip = null;
		gain = null;
	}

	/** Decodes the file (OGG or WAV/AIFF/AU). On failure the current music is left untouched. */
	public static void load(Path file) throws Exception {
		String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
		AudioFormat format;
		byte[] pcm;

		if (name.endsWith(".ogg")) {
			byte[] raw = java.nio.file.Files.readAllBytes(file);
			ByteBuffer buf = MemoryUtil.memAlloc(raw.length);
			try (MemoryStack stack = MemoryStack.stackPush()) {
				buf.put(raw).flip();
				IntBuffer channels = stack.mallocInt(1);
				IntBuffer rate = stack.mallocInt(1);
				ShortBuffer samples = STBVorbis.stb_vorbis_decode_memory(buf, channels, rate);
				if (samples == null) throw new IOException("Not a valid OGG Vorbis file");
				try {
					ByteBuffer bytes = ByteBuffer.allocate(samples.remaining() * 2).order(ByteOrder.LITTLE_ENDIAN);
					bytes.asShortBuffer().put(samples);
					pcm = bytes.array();
					format = new AudioFormat(rate.get(0), 16, channels.get(0), true, false);
				} finally {
					MemoryUtil.memFree(samples);
				}
			} finally {
				MemoryUtil.memFree(buf);
			}
		} else {
			try (AudioInputStream in = AudioSystem.getAudioInputStream(file.toFile())) {
				AudioFormat base = in.getFormat();
				AudioFormat decoded = new AudioFormat(AudioFormat.Encoding.PCM_SIGNED, base.getSampleRate(), 16,
					base.getChannels(), base.getChannels() * 2, base.getSampleRate(), false);
				try (AudioInputStream din = AudioSystem.getAudioInputStream(decoded, in)) {
					pcm = din.readAllBytes();
					format = decoded;
				}
			}
		}

		Clip newClip = AudioSystem.getClip();
		newClip.open(format, pcm, 0, pcm.length);

		clear();
		clip = newClip;
		gain = clip.isControlSupported(FloatControl.Type.MASTER_GAIN)
			? (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN) : null;
		clip.setFramePosition(0);
		// starts on the next tick() if we're on the menu
	}

	public static void tick(MinecraftClient client) {
		if (clip == null) return;

		boolean onMenu = client.world == null;
		if (onMenu) {
			// silence the vanilla menu music while ours is active
			client.getMusicTracker().stop();
			updateVolume(client);
			if (!clip.isRunning()) clip.loop(Clip.LOOP_CONTINUOUSLY);
		} else if (clip.isRunning()) {
			clip.stop();
		}
	}

	private static void updateVolume(MinecraftClient client) {
		if (gain == null) return;
		float vol = client.options.getSoundVolume(SoundCategory.MASTER)
			* client.options.getSoundVolume(SoundCategory.MUSIC);
		float db = vol <= 0.0001f ? gain.getMinimum() : (float) (20.0 * Math.log10(vol));
		gain.setValue(Math.max(gain.getMinimum(), Math.min(gain.getMaximum(), db)));
	}
}
