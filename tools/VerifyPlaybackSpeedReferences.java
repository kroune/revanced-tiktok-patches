import com.android.tools.smali.dexlib2.Opcodes;
import com.android.tools.smali.dexlib2.iface.ClassDef;
import com.android.tools.smali.dexlib2.iface.Field;
import com.android.tools.smali.dexlib2.iface.Method;
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction;
import com.android.tools.smali.dexlib2.iface.reference.FieldReference;
import com.android.tools.smali.dexlib2.iface.reference.MethodReference;
import com.android.tools.smali.dexlib2.iface.reference.Reference;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Checks that the playback-speed hooks point to declarations present in the patched APK. */
public class VerifyPlaybackSpeedReferences {
    private static final String BASE_PANEL = "Lcom/ss/android/ugc/aweme/feed/panel/BaseListFragmentPanel;";
    private static final String AWEME = "Lcom/ss/android/ugc/aweme/feed/model/Aweme;";
    private static final String CONTROLLER = "Lcom/ss/android/ugc/aweme/feed/controller/PlayerController;";
    private static final String CONTROLLER_FIELD = "Lcom/ss/android/ugc/aweme/feed/controller/I18nPlayerController;";

    public static void main(String[] args) throws Exception {
        if (args.length != 1) throw new IllegalArgumentException("Usage: VerifyPlaybackSpeedReferences <patched.apk>");
        File apk = new File(args[0]);
        var container = com.android.tools.smali.dexlib2.DexFileFactory.loadDexContainer(apk, Opcodes.getDefault());
        List<String> dexEntries = container.getDexEntryNames();

        ClassDef panel = null;
        for (String entry : dexEntries) {
            for (ClassDef candidate : container.getEntry(entry).getDexFile().getClasses()) {
                if (candidate.getType().equals(BASE_PANEL)) {
                    if (panel != null) throw new IllegalStateException("Duplicate BaseListFragmentPanel");
                    panel = candidate;
                }
            }
        }
        if (panel == null) throw new IllegalStateException("BaseListFragmentPanel not found");

        Set<MethodReference> methodsToResolve = new LinkedHashSet<>();
        Set<FieldReference> fieldsToResolve = new LinkedHashSet<>();
        Set<MethodReference> speedHelpers = new HashSet<>();
        int speedCalls = 0;
        for (Method method : panel.getMethods()) {
            if (!method.getName().equals("onFeedSpeedSelectedEvent") &&
                !method.getName().equals("onRenderFirstFrame")) continue;
            if (method.getImplementation() == null) throw new IllegalStateException("Missing hook body: " + method);
            for (var instruction : method.getImplementation().getInstructions()) {
                if (!(instruction instanceof ReferenceInstruction referenceInstruction)) continue;
                Reference reference = referenceInstruction.getReference();
                if (reference instanceof MethodReference call) {
                    boolean isAwemeGetter = call.getDefiningClass().equals(BASE_PANEL) &&
                        call.getReturnType().equals(AWEME) && call.getParameterTypes().isEmpty();
                    boolean isSpeedHelper = call.getReturnType().equals("F") &&
                        call.getParameterTypes().size() == 1 && call.getParameterTypes().get(0).toString().equals(AWEME);
                    boolean isSetSpeed = call.getDefiningClass().equals(CONTROLLER) &&
                        call.getReturnType().equals("V") && call.getParameterTypes().size() == 1 &&
                        call.getParameterTypes().get(0).toString().equals("F");
                    if (isAwemeGetter || isSpeedHelper || isSetSpeed) methodsToResolve.add(call);
                    if (isSpeedHelper) {
                        speedHelpers.add(call);
                        speedCalls++;
                    }
                } else if (reference instanceof FieldReference field && field.getType().equals(CONTROLLER_FIELD)) {
                    fieldsToResolve.add(field);
                }
            }
        }
        if (speedHelpers.size() != 2 || speedCalls < 4) {
            throw new IllegalStateException("Expected two speed helpers and at least four calls, found " +
                speedHelpers.size() + " helpers in " + speedCalls + " calls");
        }

        Set<String> wantedTypes = new HashSet<>();
        methodsToResolve.forEach(method -> wantedTypes.add(method.getDefiningClass()));
        fieldsToResolve.forEach(field -> wantedTypes.add(field.getDefiningClass()));
        Map<String, ClassDef> declarations = new HashMap<>();
        for (String entry : dexEntries) {
            for (ClassDef candidate : container.getEntry(entry).getDexFile().getClasses()) {
                if (wantedTypes.contains(candidate.getType())) declarations.put(candidate.getType(), candidate);
            }
        }

        for (MethodReference wanted : methodsToResolve) {
            ClassDef owner = declarations.get(wanted.getDefiningClass());
            boolean found = owner != null &&
                iterable(owner.getMethods()).stream().anyMatch(method -> sameMethod(method, wanted));
            if (!found) throw new IllegalStateException("Unresolved injected method reference: " + wanted);
        }
        for (FieldReference wanted : fieldsToResolve) {
            ClassDef owner = declarations.get(wanted.getDefiningClass());
            boolean found = owner != null && iterable(owner.getFields()).stream().anyMatch(field -> sameField(field, wanted));
            if (!found) throw new IllegalStateException("Unresolved injected field reference: " + wanted);
        }
        System.out.println("Verified playback-speed references: " + methodsToResolve.size() + " methods, " +
            fieldsToResolve.size() + " fields, " + speedHelpers.size() + " helpers");
    }

    private static boolean sameMethod(Method method, MethodReference reference) {
        return method.getName().equals(reference.getName()) &&
            method.getReturnType().equals(reference.getReturnType()) &&
            method.getParameterTypes().toString().equals(reference.getParameterTypes().toString());
    }

    private static boolean sameField(Field field, FieldReference reference) {
        return field.getName().equals(reference.getName()) && field.getType().equals(reference.getType());
    }

    private static <T> List<T> iterable(Iterable<? extends T> values) {
        List<T> result = new ArrayList<>();
        values.forEach(result::add);
        return result;
    }
}
