import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import jdk.internal.org.objectweb.asm.*;

/**
 * Mengisi glfwWaitEvents/glfwWaitEventsTimeout yang kosong di jar LWJGL dengan jeda sungguhan (AmberWait).
 *
 * Pakai (JDK 17/21, dari folder ini):
 *   java -m jdk.compiler/com.sun.tools.javac.Main --release 8 -d out AmberWait.java
 *   java --add-exports java.base/jdk.internal.org.objectweb.asm=ALL-UNNAMED PatchGlfwWait.java <jar> out
 * Lalu salin SHA-1 jar yang baru ke berkas "version" di folder asetnya, supaya HP yang sudah memasang
 * versi lama menyalin ulang LWJGL.
 */
public class PatchGlfwWait {
    private static final String GLFW = "org/lwjgl/glfw/GLFW.class";
    private static final String HELPER = "org/lwjgl/glfw/AmberWait.class";

    public static void main(String[] args) throws Exception {
        Path jar = Paths.get(args[0]);
        byte[] helper = Files.readAllBytes(Paths.get(args[1], HELPER));
        byte[] original;
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            if (zip.getEntry(HELPER) != null) throw new IllegalStateException(jar + " sudah ditambal");
            try (InputStream in = zip.getInputStream(zip.getEntry(GLFW))) {
                original = in.readAllBytes();
            }
        }
        byte[] patched = patch(original);
        Path tmp = Files.createTempDirectory("glfw");
        Path dir = Files.createDirectories(tmp.resolve("org/lwjgl/glfw"));
        Files.write(dir.resolve("GLFW.class"), patched);
        Files.write(dir.resolve("AmberWait.class"), helper);
        // "zip" hanya menulis ulang dua entri ini; entri lain tetap byte demi byte (delta patch jadi kecil).
        for (String name : new String[] {GLFW, HELPER}) {
            Files.setLastModifiedTime(tmp.resolve(name), java.nio.file.attribute.FileTime.fromMillis(315532800000L + 86400000L));
        }
        Process p = new ProcessBuilder("zip", "-q", "-X", jar.toAbsolutePath().toString(), GLFW, HELPER)
            .directory(tmp.toFile()).inheritIO().start();
        if (p.waitFor() != 0) throw new IllegalStateException("zip gagal");
        System.out.println("ditambal: " + jar);
    }

    private static byte[] patch(byte[] bytes) {
        ClassReader reader = new ClassReader(bytes);
        ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
        final Set<String> done = new HashSet<>();
        reader.accept(new ClassVisitor(Opcodes.ASM8, writer) {
            @Override
            public MethodVisitor visitMethod(int access, String name, String desc, String sig, String[] ex) {
                boolean timeout = name.equals("glfwWaitEventsTimeout") && desc.equals("(D)V");
                boolean plain = name.equals("glfwWaitEvents") && desc.equals("()V");
                MethodVisitor mv = super.visitMethod(access, name, desc, sig, ex);
                if (!timeout && !plain) return mv;
                done.add(name);
                mv.visitCode();
                if (timeout) {
                    mv.visitVarInsn(Opcodes.DLOAD, 0);
                    mv.visitMethodInsn(Opcodes.INVOKESTATIC, "org/lwjgl/glfw/AmberWait", "waitSeconds", "(D)V", false);
                } else {
                    mv.visitMethodInsn(Opcodes.INVOKESTATIC, "org/lwjgl/glfw/AmberWait", "idle", "()V", false);
                }
                mv.visitInsn(Opcodes.RETURN);
                mv.visitMaxs(0, 0);
                mv.visitEnd();
                return null; // isi lama dibuang
            }
        }, 0);
        if (done.size() != 2) throw new IllegalStateException("metode tidak lengkap: " + done);
        return writer.toByteArray();
    }
}
