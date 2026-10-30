package dev.minetex.core;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.scilab.forge.jlatexmath.TeXConstants;
import org.scilab.forge.jlatexmath.TeXFormula;
import org.scilab.forge.jlatexmath.TeXIcon;

/**
 * Headless, local rendering of a deliberately restricted math dialect.
 * Arbitrary TeX programs, macro definitions, file access and dimensions are unsupported.
 */
public final class FormulaRenderer {
    public static final int MAX_SOURCE_LENGTH = 512;
    public static final int MAX_WIDTH = 1024;
    public static final int MAX_HEIGHT = 256;
    public static final int MAX_CACHE_ENTRIES = 128;
    private static final long MAX_CACHE_BYTES = 8L * 1024 * 1024;
    private static final int MAX_NESTING = 16;
    private static final int MAX_COMMANDS = 64;
    private static final Set<String> ENVIRONMENTS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "matrix", "pmatrix", "bmatrix", "Bmatrix", "vmatrix", "Vmatrix",
            "smallmatrix", "cases", "aligned", "gathered")));
    private static final Set<String> COMMANDS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList((
            "frac dfrac tfrac sqrt binom dbinom tbinom "
            + "sum prod coprod int iint iiint oint lim limsup liminf sup inf max min "
            + "sin cos tan cot sec csc arcsin arccos arctan sinh cosh tanh "
            + "log ln exp det gcd dim ker deg arg Pr "
            + "alpha beta gamma delta epsilon varepsilon zeta eta theta vartheta iota "
            + "kappa lambda mu nu xi omicron pi varpi rho varrho sigma varsigma tau "
            + "upsilon phi varphi chi psi omega Gamma Delta Theta Lambda Xi Pi Sigma "
            + "Upsilon Phi Psi Omega "
            + "infty partial nabla ell hbar imath jmath Re Im aleph emptyset varnothing "
            + "forall exists nexists neg land lor wedge vee cap cup subset supset "
            + "subseteq supseteq nsubseteq nsupseteq in notin ni setminus "
            + "le leq ge geq ne neq approx sim simeq equiv propto ll gg "
            + "pm mp times div cdot ast star circ bullet oplus otimes "
            + "to rightarrow leftarrow leftrightarrow Rightarrow Leftarrow Leftrightarrow "
            + "mapsto longrightarrow longleftarrow longleftrightarrow implies iff "
            + "uparrow downarrow updownarrow "
            + "ldots cdots vdots ddots dots angle triangle perp parallel "
            + "langle rangle lbrace rbrace lvert rvert lVert rVert vert Vert "
            + "lfloor rfloor lceil rceil "
            + "left right big Big bigg Bigg bigl bigr Bigl Bigr biggl biggr Biggl Biggr "
            + "overline underline bar hat widehat tilde widetilde vec dot ddot "
            + "overbrace underbrace overset underset stackrel substack "
            + "text textrm textbf textit mathrm mathbf mathit mathsf mathtt mathcal "
            + "mathbb mathfrak boldsymbol operatorname "
            + "displaystyle textstyle scriptstyle scriptscriptstyle limits nolimits "
            + "begin end").split(" "))));

    private final int fontSize;
    private final Color color;
    private final Map<String, Optional<RenderedFormula>> cache =
            new LinkedHashMap<>(16, 0.75f, true);
    private long cacheBytes;

    public static final class RenderedFormula {
        private final BufferedImage image;
        private final int baseline;

        public RenderedFormula(BufferedImage image, int baseline) {
            this.image = image;
            this.baseline = baseline;
        }

        public BufferedImage image() {
            return image;
        }

        public int baseline() {
            return baseline;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof RenderedFormula)) {
                return false;
            }
            RenderedFormula formula = (RenderedFormula) other;
            return Objects.equals(image, formula.image) && baseline == formula.baseline;
        }

        @Override
        public int hashCode() {
            return 31 * Objects.hashCode(image) + Integer.hashCode(baseline);
        }

        @Override
        public String toString() {
            return "RenderedFormula[image=" + image + ", baseline=" + baseline + "]";
        }
    }

    public FormulaRenderer() {
        this(24, 0xffffffff);
    }

    public FormulaRenderer(int fontSize, int argb) {
        if (fontSize < 8 || fontSize > 64) {
            throw new IllegalArgumentException("Font size must be between 8 and 64");
        }
        this.fontSize = fontSize;
        this.color = new Color(argb, true);
    }

    /** Empty means the caller should display the original source, including delimiters. */
    public synchronized Optional<RenderedFormula> render(String source) {
        Objects.requireNonNull(source, "source");
        // Do not retain oversized attacker-controlled keys even in the failure cache.
        if (source.length() > MAX_SOURCE_LENGTH) {
            return Optional.empty();
        }
        Optional<RenderedFormula> cached = cache.get(source);
        if (cached != null) {
            return cached;
        }
        Optional<RenderedFormula> result = isSupported(source) ? rasterize(source) : Optional.empty();
        cache.put(source, result);
        cacheBytes += bytes(result);
        while (cache.size() > MAX_CACHE_ENTRIES || cacheBytes > MAX_CACHE_BYTES) {
            Iterator<Map.Entry<String, Optional<RenderedFormula>>> oldest = cache.entrySet().iterator();
            cacheBytes -= bytes(oldest.next().getValue());
            oldest.remove();
        }
        return result;
    }

    public synchronized void clear() {
        cache.clear();
        cacheBytes = 0;
    }

    private Optional<RenderedFormula> rasterize(String source) {
        try {
            TeXIcon icon = new TeXFormula(source).createTeXIcon(TeXConstants.STYLE_DISPLAY, fontSize);
            int width = icon.getIconWidth();
            int height = icon.getIconHeight();
            if (width <= 0 || height <= 0 || width > MAX_WIDTH || height > MAX_HEIGHT) {
                return Optional.empty();
            }
            BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
            Graphics2D graphics = image.createGraphics();
            try {
                icon.setForeground(color);
                icon.paintIcon(null, graphics, 0, 0);
            } finally {
                graphics.dispose();
            }
            return Optional.of(new RenderedFormula(image, height - icon.getIconDepth()));
        } catch (RuntimeException exception) {
            // Invalid or unsupported user math is ordinary text, not a render failure.
            return Optional.empty();
        }
    }

    private static long bytes(Optional<RenderedFormula> result) {
        return result.map(value -> 4L * value.image().getWidth() * value.image().getHeight()).orElse(0L);
    }

    private static boolean isSupported(String source) {
        if (source.codePoints().allMatch(Character::isWhitespace)) {
            return false;
        }
        int depth = 0;
        int commands = 0;
        for (int cursor = 0; cursor < source.length(); cursor++) {
            char value = source.charAt(cursor);
            if (Character.isISOControl(value) && value != '\n' && value != '\t') {
                return false;
            }
            if (value == '{' && ++depth > MAX_NESTING) {
                return false;
            }
            if (value == '}' && --depth < 0) {
                return false;
            }
            if (value != '\\') {
                continue;
            }
            if (++commands > MAX_COMMANDS || ++cursor >= source.length()) {
                return false;
            }
            int commandStart = cursor;
            if (!Character.isLetter(source.charAt(cursor))) {
                // Fixed TeX spacing, escaped punctuation and matrix row breaks only.
                if (" ,;:!{}_%#&$|\\".indexOf(source.charAt(cursor)) < 0) {
                    return false;
                }
                continue;
            }
            while (cursor < source.length() && Character.isLetter(source.charAt(cursor))) {
                cursor++;
            }
            String command = source.substring(commandStart, cursor);
            if (!COMMANDS.contains(command)) {
                return false;
            }
            if (command.equals("begin") || command.equals("end")) {
                int openingBrace = cursor;
                while (openingBrace < source.length() && Character.isWhitespace(source.charAt(openingBrace))) {
                    openingBrace++;
                }
                int closingBrace = source.indexOf('}', openingBrace);
                if (openingBrace >= source.length() || source.charAt(openingBrace) != '{'
                        || closingBrace < 0
                        || !ENVIRONMENTS.contains(source.substring(openingBrace + 1, closingBrace))) {
                    return false;
                }
            }
            cursor--;
        }
        return depth == 0;
    }
}
