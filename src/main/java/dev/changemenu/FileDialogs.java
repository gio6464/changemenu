package dev.changemenu;

import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

public final class FileDialogs {
	private FileDialogs() {}

	/** Opens the native file picker. Returns the chosen path or null if cancelled. */
	public static String open(String title, String description, String... patterns) {
		try (MemoryStack stack = MemoryStack.stackPush()) {
			PointerBuffer filters = stack.mallocPointer(patterns.length);
			for (String p : patterns) filters.put(stack.UTF8(p));
			filters.flip();
			return TinyFileDialogs.tinyfd_openFileDialog(title, null, filters, description, false);
		}
	}
}
