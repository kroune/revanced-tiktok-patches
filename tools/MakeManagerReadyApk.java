import com.android.tools.smali.dexlib2.Opcodes;
import com.android.tools.smali.dexlib2.iface.ClassDef;
import com.android.tools.smali.dexlib2.iface.DexFile;
import lanchon.multidexlib2.BasicDexFileNamer;
import lanchon.multidexlib2.MultiDexIO;

import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/** Creates a reduced-DEX TikTok APK for ReVanced Manager. */
public class MakeManagerReadyApk {
    private static final String HIDDEN_DEX_PREFIX = "assets/revanced/dex/";

    public static void main(String[] args) throws Exception {
        if (args.length != 3) {
            throw new IllegalArgumentException(
                "Usage: MakeManagerReadyApk <standalone.apk> <manager-visible-classes.txt> <output.apk>"
            );
        }
        File inputApk = new File(args[0]);
        Path visibleClassList = Path.of(args[1]);
        File outputApk = new File(args[2]);
        Path visibleDexDir = Files.createTempDirectory("tiktok-manager-visible-dex");

        try {
            Set<String> visibleTypes = Files.readAllLines(visibleClassList).stream()
                .map(String::trim)
                .filter(line -> !line.isEmpty() && !line.startsWith("#"))
                .collect(Collectors.toCollection(LinkedHashSet::new));
            Set<ClassDef> visibleClasses = writeVisibleDex(inputApk, visibleTypes, visibleDexDir.toFile());
            writeApk(inputApk, visibleDexDir, outputApk);
            System.out.println("Created " + outputApk + " with " + visibleClasses.size() + " visible classes");
        } finally {
            Files.walk(visibleDexDir)
                .sorted(Comparator.reverseOrder())
                .forEach(path -> path.toFile().delete());
        }
    }

    private static Set<ClassDef> writeVisibleDex(File apk, Set<String> visibleTypes, File outputDir) throws Exception {
        DexFile input = MultiDexIO.readDexFile(true, apk, new BasicDexFileNamer(), null, null);
        Set<ClassDef> visibleClasses = input.getClasses().stream()
            .filter(classDef -> visibleTypes.contains(classDef.getType()))
            .collect(Collectors.toCollection(LinkedHashSet::new));
        Set<String> missingTypes = visibleTypes.stream()
            .filter(type -> visibleClasses.stream().noneMatch(classDef -> classDef.getType().equals(type)))
            .collect(Collectors.toSet());
        if (!missingTypes.isEmpty()) throw new IllegalStateException("Missing classes: " + missingTypes);

        DexFile subset = new DexFile() {
            @Override public Set<? extends ClassDef> getClasses() { return visibleClasses; }
            @Override public Opcodes getOpcodes() { return input.getOpcodes(); }
        };
        MultiDexIO.writeDexFile(true, -1, outputDir, new BasicDexFileNamer(), subset, 65536, null);
        return visibleClasses;
    }

    private static void writeApk(File inputApk, Path visibleDexDir, File outputApk) throws Exception {
        if (outputApk.getParentFile() != null) outputApk.getParentFile().mkdirs();
        try (ZipFile input = new ZipFile(inputApk);
             ZipOutputStream output = new ZipOutputStream(Files.newOutputStream(outputApk.toPath()))) {
            for (ZipEntry sourceEntry : input.stream().toList()) {
                byte[] data;
                try (InputStream stream = input.getInputStream(sourceEntry)) {
                    data = stream.readAllBytes();
                }
                boolean isDex = sourceEntry.getName().startsWith("classes") && sourceEntry.getName().endsWith(".dex");
                String name = isDex ? HIDDEN_DEX_PREFIX + sourceEntry.getName() : sourceEntry.getName();
                int method = isDex ? ZipEntry.DEFLATED : sourceEntry.getMethod();
                if (sourceEntry.getName().equals("AndroidManifest.xml")) method = ZipEntry.STORED;
                writeEntry(output, name, data, method, sourceEntry.getTime());
            }
            try (var paths = Files.list(visibleDexDir)) {
                for (Path path : paths.filter(path -> path.getFileName().toString().endsWith(".dex")).toList()) {
                    writeEntry(output, path.getFileName().toString(), Files.readAllBytes(path), ZipEntry.STORED, 0L);
                }
            }
        }
    }

    private static void writeEntry(ZipOutputStream output, String name, byte[] data, int method, long time) throws Exception {
        CRC32 crc = new CRC32();
        crc.update(data);
        ZipEntry entry = new ZipEntry(name);
        entry.setTime(time);
        entry.setMethod(method);
        entry.setSize(data.length);
        entry.setCrc(crc.getValue());
        if (method == ZipEntry.STORED) entry.setCompressedSize(data.length);
        output.putNextEntry(entry);
        output.write(data);
        output.closeEntry();
    }
}
