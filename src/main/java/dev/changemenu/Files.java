package dev.changemenu;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.StandardCopyOption;
import java.nio.file.Path;
import java.util.Locale;
import java.util.stream.Stream;

/** Stores the chosen picture/music inside .minecraft/config/changemenu/ so they survive restarts. */
public final class Files {
	private Files() {}

	private static Path dir() throws IOException {
		Path d = FabricLoader.getInstance().getConfigDir().resolve("changemenu");
		java.nio.file.Files.createDirectories(d);
		return d;
	}

	/** Finds the saved file named base.* (e.g. image.gif) or null. */
	public static Path find(String base) throws IOException {
		try (Stream<Path> s = java.nio.file.Files.list(dir())) {
			return s.filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).startsWith(base + "."))
				.findFirst().orElse(null);
		}
	}

	public static void delete(String base) throws IOException {
		Path old;
		while ((old = find(base)) != null) java.nio.file.Files.delete(old);
	}

	/** Copies the source into the config folder, replacing any previous one. */
	public static void store(Path source, String base) throws IOException {
		String name = source.getFileName().toString();
		int dot = name.lastIndexOf('.');
		String ext = dot >= 0 ? name.substring(dot).toLowerCase(Locale.ROOT) : "";
		delete(base);
		java.nio.file.Files.copy(source, dir().resolve(base + ext), StandardCopyOption.REPLACE_EXISTING);
	}
}
