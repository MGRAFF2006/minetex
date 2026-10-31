package dev.minetex.smoke;

import java.net.URLClassLoader;
import java.nio.file.Path;

final class SmokeBoundsNativeProbe {
    public static void main(String[] jars) throws Exception {
        int[][] cases = {{0,0,0,0}, {0,0,1,1}, {-3,-7,19,17}, {4,9,8,16}, {-32,5,0,9}};
        for (String jar : jars) {
            try (var loader = new URLClassLoader(new java.net.URL[]{Path.of(jar).toUri().toURL()},
                    SmokeBoundsNativeProbe.class.getClassLoader())) {
                Class<?> type = loader.loadClass("net.minecraft.client.gui.navigation.ScreenRectangle");
                var constructor = type.getConstructor(int.class, int.class, int.class, int.class);
                for (int[] box : cases) {
                    Object nativeBounds = constructor.newInstance(box[0], box[1], box[2], box[3]);
                    SmokeBounds measured = new SmokeBounds(box[0], box[1], box[2], box[3]);
                    String[] names = {"left", "top", "width", "height", "bottom"};
                    int[] values = {measured.x(), measured.top(), measured.width(), measured.height(), measured.bottom()};
                    for (int index = 0; index < names.length; index++) {
                        int actual = (Integer) type.getMethod(names[index]).invoke(nativeBounds);
                        if (actual != values[index]) {
                            throw new AssertionError(jar + " " + java.util.Arrays.toString(box) + " " + names[index]
                                    + ": native=" + actual + ", fixture=" + values[index]);
                        }
                    }
                }
                System.out.println("PASS native ScreenRectangle equivalence: " + jar + "; 5 cases/25 comparisons");
            }
        }
    }
}
