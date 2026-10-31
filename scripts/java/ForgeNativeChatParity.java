import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.*;
import org.objectweb.asm.*;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.SimpleRemapper;
import org.objectweb.asm.tree.*;

/** Build-only correction of the exact ForgeFlower 1.19 development artifact. */
public final class ForgeNativeChatParity {
    static final String OWNER = "net/minecraft/client/gui/components/ChatComponent";
    static final String ENTRY = OWNER + ".class";
    static final String VERSION_SHA1 = "14bbfb25fb1c1c798e3c9b9482b081a78d1f3a9d";
    static final String CLIENT_SHA1 = "c0898ec7c6a5a2eaa317770203a1554260699994";
    static final long CLIENT_SIZE = 21462385;
    static final String NAMED_SHA256 = "a62732c43d515068b973e3544cd6281e8cde9d26ca223d2a10405b3d845a8a09";
    static final String CLASS_SHA256 = "9f3fe47bae180b7b672763df538574f9e0c88dc38e74244615db93b23013e7ba";

    public static void main(String[] args) throws Exception {
        if (args.length == 3 && args[0].equals("validate")) {
            Path report = Path.of(args[2]);
            Path root = Path.of(args[1]);
            protectInputs(List.of(root, root.resolve("versions/1.19/1.19.json"),
                    root.resolve("versions/1.19/1.19.jar")), List.of(report));
            Files.deleteIfExists(report);
            writeReport(report, validatePrepared(Path.of(args[1])));
        } else if (args.length == 6 && args[0].equals("extract")) {
            extract(Path.of(args[1]), Path.of(args[2]), Path.of(args[3]), Path.of(args[4]), Path.of(args[5]));
        } else if (args.length == 6 && args[0].equals("derive")) {
            derive(Path.of(args[1]), Path.of(args[2]), Path.of(args[3]), Path.of(args[4]), Path.of(args[5]));
        } else {
            throw new IllegalArgumentException("Expected validate ROOT REPORT, extract ROOT MAPPINGS CLASS_DIR REPORT MAPPING_INPUT or derive NAMED DONOR OUTPUT REPORT EXPECTED_METHOD_HASH");
        }
    }

    static void require(boolean condition, String message) {
        if (!condition) throw new IllegalArgumentException(message);
    }

    static String digest(byte[] bytes, String algorithm) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance(algorithm).digest(bytes));
    }

    static String sha256(byte[] bytes) throws Exception { return digest(bytes, "SHA-256"); }

    static Path canonicalPath(Path path) throws IOException {
        // Resolve existing symlinks before interpreting '..': lexical normalization
        // first can point the guard somewhere other than recursive cleanup.
        Path absolute = path.toAbsolutePath();
        Path existing = absolute;
        while (!Files.exists(existing, LinkOption.NOFOLLOW_LINKS)) existing = existing.getParent();
        Path resolved = existing.toRealPath();
        if (existing.equals(absolute)) return resolved;
        Path tail = absolute.subpath(existing.getNameCount(), absolute.getNameCount());
        for (Path part : tail) require(!part.toString().equals(".."), "Unresolved parent traversal in parity path");
        return resolved.resolve(tail).normalize();
    }

    static void protectInputs(List<Path> inputs, List<Path> generated) throws IOException {
        for (Path input : inputs) {
            Path source = canonicalPath(input);
            for (Path output : generated) {
                Path destination = canonicalPath(output);
                require(!source.startsWith(destination) && !destination.startsWith(source)
                                && !(Files.exists(input) && Files.exists(output) && Files.isSameFile(input, output)),
                        "Cannot overwrite input game artifact or parity input: generated paths must be disjoint");
            }
        }
    }

    static Map<String, String> validatePrepared(Path root) throws Exception {
        Path version = root.resolve("versions/1.19/1.19.json");
        Path client = root.resolve("versions/1.19/1.19.jar");
        require(Files.isRegularFile(version) && Files.isRegularFile(client),
                "Missing prepared official 1.19 installation; set -PforgeNativeClientRoot");
        require(digest(Files.readAllBytes(version), "SHA-1").equals(VERSION_SHA1), "Unexpected official 1.19 version JSON");
        require(Files.size(client) == CLIENT_SIZE, "Unexpected official 1.19 client size");
        byte[] clientBytes = Files.readAllBytes(client);
        require(digest(clientBytes, "SHA-1").equals(CLIENT_SHA1), "Unexpected official 1.19 client checksum");
        return Map.of("minecraft", "1.19", "client_sha1", CLIENT_SHA1,
                "client_sha256", sha256(clientBytes), "version_sha1", VERSION_SHA1);
    }

    static void extract(Path root, Path mappings, Path classes, Path report, Path mappingInput) throws Exception {
        protectInputs(List.of(root, root.resolve("versions/1.19/1.19.json"),
                        root.resolve("versions/1.19/1.19.jar"), mappings, mappingInput),
                List.of(classes, report, methodHashFile(report)));
        // Reports may not live inside the recursively cleared class output either.
        protectInputs(List.of(report, methodHashFile(report)), List.of(classes));
        Files.deleteIfExists(report);
        Files.deleteIfExists(methodHashFile(report));
        // Clear only this task's previous generated class, before validating inputs.
        if (Files.exists(classes)) {
            try (var files = Files.walk(classes)) {
                for (Path file : files.sorted(Comparator.reverseOrder()).toList()) Files.delete(file);
            }
        }
        Map<String, String> provenance = new TreeMap<>(validatePrepared(root));
        Path client = root.resolve("versions/1.19/1.19.jar");

        String obfOwner = null, obfMethod = null;
        for (String line : Files.readAllLines(mappings, StandardCharsets.UTF_8)) {
            String[] words = line.trim().split("\\s+");
            if (words.length == 3 && words[0].equals("CL:") && words[1].equals(OWNER)) {
                require(obfOwner == null, "Duplicate ChatComponent class mapping");
                obfOwner = words[2];
            }
            if (words.length == 5 && words[0].equals("MD:") && words[1].equals(OWNER + "/getHeight") && words[2].equals("()I")) {
                require(obfMethod == null && words[4].equals("()I"), "Ambiguous getHeight mapping");
                obfMethod = words[3];
            }
        }
        require(obfOwner != null && obfMethod != null && obfMethod.startsWith(obfOwner + "/"), "Missing actual named-to-obfuscated mapping");
        require(!obfOwner.startsWith("/") && !obfOwner.contains("..") && !obfOwner.contains("\\"), "Unsafe mapped class name");
        byte[] donor;
        try (ZipFile zip = new ZipFile(client.toFile())) { donor = entry(zip, obfOwner + ".class"); }
        ClassNode node = read(donor);
        require(node.name.equals(obfOwner), "Donor owner differs from mapping");
        method(node, obfMethod.substring(obfMethod.lastIndexOf('/') + 1), "()I");
        MethodNode nativeNamed = namedNativeMethod(donor, mappings);
        validateNativeBody(nativeNamed);
        String nativeMethodHash = sha256(canonical(nativeNamed).getBytes(StandardCharsets.UTF_8));
        Path output = classes.resolve(obfOwner + ".class");
        Files.createDirectories(output.getParent());
        Files.write(output, donor);
        provenance.put("donor_class_sha256", sha256(donor));
        provenance.put("obfuscated_class", obfOwner);
        provenance.put("to_obf_sha256", sha256(Files.readAllBytes(mappingInput)));
        provenance.put("converted_mapping_sha256", sha256(Files.readAllBytes(mappings)));
        provenance.put("native_method_sha256", nativeMethodHash);
        writeReport(report, provenance);
        Files.writeString(methodHashFile(report), nativeMethodHash + "\n", StandardCharsets.UTF_8);
    }

    static Path methodHashFile(Path report) { return report.resolveSibling(report.getFileName() + ".method.sha256"); }

    static MethodNode namedNativeMethod(byte[] donor, Path classicMap) throws IOException {
        // Independently normalize the original native instructions with the
        // actual forward map. This checks that ART preserved the native body.
        Map<String, String> reverse = new HashMap<>();
        for (String line : Files.readAllLines(classicMap, StandardCharsets.UTF_8)) {
            String[] words = line.trim().split("\\s+");
            String key = null, value = null;
            if (words.length == 3 && words[0].equals("CL:")) { key = words[2]; value = words[1]; }
            else if (words.length == 3 && words[0].equals("FD:")) {
                int split = words[2].lastIndexOf('/');
                key = words[2].substring(0, split) + "." + words[2].substring(split + 1);
                value = words[1].substring(words[1].lastIndexOf('/') + 1);
            } else if (words.length == 5 && words[0].equals("MD:")) {
                int split = words[3].lastIndexOf('/');
                key = words[3].substring(0, split) + "." + words[3].substring(split + 1) + words[4];
                value = words[1].substring(words[1].lastIndexOf('/') + 1);
            }
            if (key != null) {
                String old = reverse.put(key, value);
                require(old == null || old.equals(value), "Ambiguous reverse native mapping " + key);
            }
        }
        ClassNode result = new ClassNode();
        new ClassReader(donor).accept(new ClassRemapper(result, new SimpleRemapper(Opcodes.ASM9, reverse)), 0);
        require(result.name.equals(OWNER), "Reverse native map did not select ChatComponent");
        return method(result, "getHeight", "()I");
    }

    static void derive(Path named, Path donorJar, Path output, Path report, Path expectedMethodHash) throws Exception {
        protectInputs(List.of(named, donorJar, expectedMethodHash), List.of(output, report));
        Files.deleteIfExists(report);
        Files.deleteIfExists(output);
        byte[] original, donor;
        require(sha256(Files.readAllBytes(named)).equals(NAMED_SHA256), "Unrecognized original named Forge archive");
        try (ZipFile zip = new ZipFile(named.toFile())) { original = entry(zip, ENTRY); }
        require(sha256(original).equals(CLASS_SHA256), "Unrecognized original ChatComponent class");
        try (ZipFile zip = new ZipFile(donorJar.toFile())) {
            donor = entry(zip, ENTRY);
            require(zip.stream().filter(e -> e.getName().endsWith(".class")).count() == 1, "Donor must contain exactly one class");
        }
        ClassNode nativeClass = read(donor);
        require(nativeClass.name.equals(OWNER), "Remapped donor has wrong owner");
        MethodNode nativeMethod = method(nativeClass, "getHeight", "()I");
        validateNativeBody(nativeMethod);
        require(sha256(canonical(nativeMethod).getBytes(StandardCharsets.UTF_8)).equals(Files.readString(expectedMethodHash).trim()),
                "Renamer output differs from independently mapped original native method");
        try (ZipFile zip = new ZipFile(named.toFile())) { validateReferences(nativeMethod, zip); }
        require(!allPathsDivide(method(read(original), "getHeight", "()I")), "Original method no longer has the known spacing defect");
        byte[] corrected = graft(original, donor);
        require(canonical(method(read(corrected), "getHeight", "()I")).equals(canonical(nativeMethod)), "Derived code differs from native donor");
        verifyPreservedMembers(original, corrected);
        rewriteArchive(named, output, ENTRY, corrected);
        writeReport(report, Map.of("minecraft", "1.19", "forge", "1.19-41.1.0",
                "original_sha256", NAMED_SHA256, "derived_sha256", sha256(Files.readAllBytes(output)),
                "original_class_sha256", CLASS_SHA256, "derived_class_sha256", sha256(corrected),
                "remapped_donor_class_sha256", sha256(donor), "native_method_sha256", sha256(canonical(nativeMethod).getBytes(StandardCharsets.UTF_8)),
                "changed_entry", ENTRY, "native_control_flow", "both focus paths read spacing and divide before return"));
    }

    static ClassNode read(byte[] bytes) {
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        return node;
    }

    static MethodNode method(ClassNode node, String name, String desc) {
        var found = node.methods.stream().filter(m -> m.name.equals(name) && m.desc.equals(desc)).toList();
        require(found.size() == 1, "Expected one " + node.name + "." + name + desc);
        return found.get(0);
    }

    static byte[] graft(byte[] original, byte[] donor) {
        ClassNode source = read(donor);
        ClassNode destinationClass = read(original);
        require(source.name.equals(destinationClass.name), "Donor and target owners differ");
        require(source.version == Opcodes.V17 && destinationClass.version == source.version, "Expected Java17 native and named classes");
        MethodNode replacement = method(source, "getHeight", "()I");
        require(replacement.attrs == null, "Unexpected donor method attributes");
        ClassReader reader = new ClassReader(original);
        ClassWriter writer = new ClassWriter(reader, 0);
        int[] count = {0};
        reader.accept(new ClassVisitor(Opcodes.ASM9, writer) {
            @Override public MethodVisitor visitMethod(int access, String name, String desc, String signature, String[] exceptions) {
                MethodVisitor destination = super.visitMethod(access, name, desc, signature, exceptions);
                if (!name.equals("getHeight") || !desc.equals("()I")) return destination;
                require((access & ~Opcodes.ACC_DEPRECATED) == (replacement.access & ~Opcodes.ACC_DEPRECATED), "Donor method access differs");
                count[0]++;
                return new MethodNode(Opcodes.ASM9, access, name, desc, signature, exceptions) {
                    @Override public void visitEnd() {
                        require(attrs == null, "Unexpected destination method attributes");
                        // Preserve destination member annotations/access. Replace Code only.
                        instructions = replacement.instructions;
                        tryCatchBlocks = replacement.tryCatchBlocks;
                        localVariables = replacement.localVariables;
                        visibleLocalVariableAnnotations = replacement.visibleLocalVariableAnnotations;
                        invisibleLocalVariableAnnotations = replacement.invisibleLocalVariableAnnotations;
                        maxStack = replacement.maxStack;
                        maxLocals = replacement.maxLocals;
                        accept(destination);
                    }
                };
            }
        }, 0);
        require(count[0] == 1, "Expected exactly one destination getHeight()I");
        return writer.toByteArray();
    }

    static List<AbstractInsnNode> code(MethodNode method) {
        return Arrays.stream(method.instructions.toArray()).filter(i -> i.getOpcode() >= 0).toList();
    }

    static int target(List<AbstractInsnNode> code, LabelNode label) {
        AbstractInsnNode next = label;
        while (next != null && next.getOpcode() < 0) next = next.getNext();
        int index = code.indexOf(next);
        require(index >= 0, "Branch targets outside method code");
        return index;
    }

    static boolean allPathsDivide(MethodNode method) {
        var code = code(method);
        require(!code.isEmpty() && method.tryCatchBlocks.isEmpty(), "Unexpected empty or exception-handling body");
        var pending = new ArrayDeque<int[]>();
        Set<String> seen = new HashSet<>();
        pending.add(new int[]{0, 0});
        int returns = 0;
        while (!pending.isEmpty()) {
            int[] state = pending.removeFirst(); int pc = state[0], flags = state[1];
            require(pc < code.size(), "Control flow falls outside method");
            if (!seen.add(pc + ":" + flags)) continue;
            AbstractInsnNode instruction = code.get(pc);
            if (instruction instanceof MethodInsnNode call && call.owner.equals("net/minecraft/client/Options") && call.name.equals("chatLineSpacing")) flags |= 1;
            if (instruction.getOpcode() == Opcodes.DDIV) { if ((flags & 1) == 0) return false; flags |= 2; }
            if (instruction.getOpcode() == Opcodes.IRETURN) { if (flags != 3) return false; returns++; continue; }
            if (instruction instanceof JumpInsnNode jump) {
                require(jump.getOpcode() == Opcodes.GOTO || jump.getOpcode() == Opcodes.IFEQ, "Unexpected branch opcode");
                int destination = target(code, jump.label);
                require(destination > pc, "Unexpected backward branch");
                pending.add(new int[]{destination, flags});
                if (jump.getOpcode() == Opcodes.GOTO) continue;
            }
            require(!(instruction instanceof TableSwitchInsnNode) && !(instruction instanceof LookupSwitchInsnNode), "Unexpected switch");
            pending.add(new int[]{pc + 1, flags});
        }
        return returns > 0;
    }

    static void validateNativeBody(MethodNode method) {
        Set<Integer> allowed = Set.of(Opcodes.ALOAD, Opcodes.GETFIELD, Opcodes.INVOKEVIRTUAL,
                Opcodes.INVOKESTATIC, Opcodes.IFEQ, Opcodes.GOTO, Opcodes.CHECKCAST,
                Opcodes.DCONST_1, Opcodes.DADD, Opcodes.DDIV, Opcodes.IRETURN);
        var code = code(method);
        for (var instruction : code) {
            require(allowed.contains(instruction.getOpcode()), "Unexpected native opcode");
            if (instruction instanceof VarInsnNode variable) require(variable.var == 0, "Unexpected native local");
            if (instruction instanceof TypeInsnNode type) require(type.desc.equals("java/lang/Double"), "Unexpected native cast");
        }
        require(code.stream().filter(i -> i.getOpcode() == Opcodes.DDIV).count() == 1
                && code.stream().filter(i -> i.getOpcode() == Opcodes.IFEQ).count() == 1
                && code.stream().filter(i -> i.getOpcode() == Opcodes.GOTO).count() == 1
                && code.stream().filter(i -> i.getOpcode() == Opcodes.IRETURN).count() == 1,
                "Unexpected native focus/division structure");
        require(allPathsDivide(method), "Native donor does not divide both focus paths by spacing");
    }

    static void validateReferences(MethodNode method, ZipFile named) throws Exception {
        Set<String> allowed = Set.of(
                OWNER + ".isChatFocused()Z", OWNER + ".getHeight(D)I",
                OWNER + ".minecraft:Lnet/minecraft/client/Minecraft;",
                "net/minecraft/client/Minecraft.options:Lnet/minecraft/client/Options;",
                "net/minecraft/client/Options.chatHeightFocused()Lnet/minecraft/client/OptionInstance;",
                "net/minecraft/client/Options.chatHeightUnfocused()Lnet/minecraft/client/OptionInstance;",
                "net/minecraft/client/Options.chatLineSpacing()Lnet/minecraft/client/OptionInstance;",
                "net/minecraft/client/OptionInstance.get()Ljava/lang/Object;",
                "java/lang/Double.doubleValue()D");
        Set<String> found = new HashSet<>();
        for (var instruction : code(method)) {
            String owner, name, desc, key; int access;
            if (instruction instanceof FieldInsnNode field) {
                owner = field.owner; name = field.name; desc = field.desc; key = owner + "." + name + ":" + desc;
                ClassNode node = read(entry(named, owner + ".class"));
                accessibleOwner(node);
                var members = node.fields.stream().filter(f -> f.name.equals(name) && f.desc.equals(desc)).toList();
                require(members.size() == 1, "Missing or ambiguous named field " + key);
                access = members.get(0).access;
                require((access & Opcodes.ACC_STATIC) == 0, "Expected instance field " + key);
            } else if (instruction instanceof MethodInsnNode call) {
                owner = call.owner; name = call.name; desc = call.desc; key = owner + "." + name + desc;
                ClassNode node;
                if (owner.equals("java/lang/Double")) {
                    try (var stream = ClassLoader.getSystemResourceAsStream(owner + ".class")) {
                        require(stream != null, "Missing Java runtime Double class"); node = read(stream.readAllBytes());
                    }
                } else node = read(entry(named, owner + ".class"));
                accessibleOwner(node);
                access = method(node, name, desc).access;
                require(((access & Opcodes.ACC_STATIC) != 0) == (call.getOpcode() == Opcodes.INVOKESTATIC), "Invocation kind mismatch " + key);
                require(!call.itf && (node.access & Opcodes.ACC_INTERFACE) == 0, "Unexpected interface invocation " + key);
            } else continue;
            require(allowed.contains(key), "Unexpected remapped donor member " + key);
            require(owner.equals(OWNER) || (access & Opcodes.ACC_PUBLIC) != 0
                    || ((access & Opcodes.ACC_PRIVATE) == 0 && owner.substring(0, owner.lastIndexOf('/')).equals(OWNER.substring(0, OWNER.lastIndexOf('/')))),
                    "Inaccessible named donor member " + key);
            found.add(key);
        }
        require(found.equals(allowed), "Missing expected native members after mapping");
    }

    static void accessibleOwner(ClassNode node) {
        require((node.access & Opcodes.ACC_PUBLIC) != 0
                || node.name.substring(0, node.name.lastIndexOf('/')).equals(OWNER.substring(0, OWNER.lastIndexOf('/'))),
                "Inaccessible named donor owner " + node.name);
    }

    static String canonical(MethodNode method) {
        var code = code(method); List<String> rows = new ArrayList<>();
        for (var i : code) {
            String row = Integer.toString(i.getOpcode());
            if (i instanceof VarInsnNode v) row += ":" + v.var;
            else if (i instanceof FieldInsnNode f) row += ":" + f.owner + "." + f.name + ":" + f.desc;
            else if (i instanceof MethodInsnNode m) row += ":" + m.owner + "." + m.name + m.desc + ":" + m.itf;
            else if (i instanceof TypeInsnNode t) row += ":" + t.desc;
            else if (i instanceof JumpInsnNode j) row += ":" + target(code, j.label);
            else require(i instanceof InsnNode, "Unsupported canonical instruction");
            rows.add(row);
        }
        return String.join("\n", rows);
    }

    // ASM returns MethodWriter directly for untouched methods, so their raw
    // method_info is copied. Independently enforce that property after writing.
    static Map<String, byte[]> rawMembers(byte[] bytes, boolean fields) {
        ClassReader reader = new ClassReader(bytes); char[] buffer = new char[reader.getMaxStringLength()];
        int position = reader.header + 6;
        position += 2 + 2 * reader.readUnsignedShort(position);
        Map<String, byte[]> result = new LinkedHashMap<>();
        for (int section = 0; section < 2; section++) {
            int count = reader.readUnsignedShort(position); position += 2;
            for (int i = 0; i < count; i++) {
                int start = position; String name = reader.readUTF8(position + 2, buffer), desc = reader.readUTF8(position + 4, buffer);
                int attributes = reader.readUnsignedShort(position + 6); position += 8;
                for (int a = 0; a < attributes; a++) position += 6 + reader.readInt(position + 2);
                if ((section == 0) == fields) require(result.put(name + desc, Arrays.copyOfRange(bytes, start, position)) == null, "Duplicate member");
            }
        }
        return result;
    }

    static Map<String, byte[]> nonCodeAttributes(byte[] method, ClassReader reader) {
        Map<String, byte[]> result = new TreeMap<>();
        int position = 8;
        result.put("header", Arrays.copyOfRange(method, 0, 6));
        for (int i = 0; i < ((method[6] & 255) << 8 | method[7] & 255); i++) {
            int nameIndex = (method[position] & 255) << 8 | method[position + 1] & 255;
            int item = reader.getItem(nameIndex), size = reader.readUnsignedShort(item);
            byte[] nameBytes = new byte[size];
            for (int b = 0; b < size; b++) nameBytes[b] = (byte) reader.readByte(item + 2 + b);
            String name = new String(nameBytes, StandardCharsets.UTF_8);
            int length = (method[position + 2] & 255) << 24 | (method[position + 3] & 255) << 16
                    | (method[position + 4] & 255) << 8 | method[position + 5] & 255;
            if (!name.equals("Code")) require(result.put(name, Arrays.copyOfRange(method, position, position + 6 + length)) == null, "Duplicate method attribute");
            position += 6 + length;
        }
        return result;
    }

    static void sameBytes(Map<String, byte[]> before, Map<String, byte[]> after, String context) {
        require(before.keySet().equals(after.keySet()), context + " member set changed");
        for (String key : before.keySet()) require(Arrays.equals(before.get(key), after.get(key)), context + " changed: " + key);
    }

    static void verifyPreservedMembers(byte[] before, byte[] after) {
        sameBytes(rawMembers(before, true), rawMembers(after, true), "Fields");
        var old = rawMembers(before, false); var corrected = rawMembers(after, false);
        sameBytes(nonCodeAttributes(old.remove("getHeight()I"), new ClassReader(before)),
                nonCodeAttributes(corrected.remove("getHeight()I"), new ClassReader(after)), "Target metadata");
        sameBytes(old, corrected, "Other methods");
    }

    static byte[] entry(ZipFile zip, String name) throws IOException {
        ZipEntry entry = zip.getEntry(name); require(entry != null, "Missing archive entry " + name);
        try (var stream = zip.getInputStream(entry)) { return stream.readAllBytes(); }
    }

    static void rewriteArchive(Path original, Path output, String changed, byte[] replacement) throws Exception {
        Files.createDirectories(output.toAbsolutePath().getParent());
        Path temporary = Files.createTempFile(output.toAbsolutePath().getParent(), "native-parity-", ".jar");
        try {
            Set<String> names = new HashSet<>(); int replaced = 0;
            try (ZipFile before = new ZipFile(original.toFile()); ZipOutputStream after = new ZipOutputStream(Files.newOutputStream(temporary))) {
                var entries = before.entries();
                while (entries.hasMoreElements()) {
                    ZipEntry entry = entries.nextElement(); String name = entry.getName();
                    require(names.add(name), "Duplicate game archive entry " + name);
                    require(!name.toUpperCase(Locale.ROOT).matches("META-INF/[^/]+\\.(SF|RSA|DSA|EC)"), "Cannot derive a signed game archive");
                    byte[] content = name.equals(changed) ? replacement : entry(before, name);
                    if (name.equals(changed)) replaced++;
                    ZipEntry copy = new ZipEntry(name); copy.setTime(entry.getTime());
                    copy.setComment(entry.getComment()); copy.setExtra(entry.getExtra()); copy.setMethod(entry.getMethod());
                    if (entry.getMethod() == ZipEntry.STORED) {
                        CRC32 crc = new CRC32(); crc.update(content); copy.setSize(content.length); copy.setCrc(crc.getValue());
                    }
                    after.putNextEntry(copy); after.write(content); after.closeEntry();
                }
            }
            require(replaced == 1, "Expected one selected class entry");
            try (ZipFile before = new ZipFile(original.toFile()); ZipFile after = new ZipFile(temporary.toFile())) {
                require(before.size() == after.size(), "Derived archive entry count differs");
                for (String name : names) if (!name.equals(changed)) require(Arrays.equals(entry(before, name), entry(after, name)), "Other archive entry changed " + name);
            }
            Files.move(temporary, output, StandardCopyOption.REPLACE_EXISTING);
        } finally { Files.deleteIfExists(temporary); }
    }

    static void writeReport(Path path, Map<String, String> values) throws IOException {
        Files.createDirectories(path.toAbsolutePath().getParent());
        List<String> rows = new ArrayList<>();
        for (var entry : new TreeMap<>(values).entrySet()) rows.add("  " + quote(entry.getKey()) + ": " + quote(entry.getValue()));
        Files.writeString(path, "{\n" + String.join(",\n", rows) + "\n}\n", StandardCharsets.UTF_8);
    }

    static String quote(String text) { return "\"" + text.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r") + "\""; }
}
