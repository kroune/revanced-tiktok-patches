package app.revanced.patches.tiktok4813.shared

import app.revanced.patcher.firstMethod
import app.revanced.patcher.patch.BytecodePatchContext
import com.android.tools.smali.dexlib2.iface.ClassDef
import com.android.tools.smali.dexlib2.iface.Method

internal data class LocatedMethod(val owner: ClassDef, val method: Method) {
    val signature = buildString {
        append(owner.type)
        append("->")
        append(method.name)
        append(method.parameterTypes.joinToString("", "(", ")"))
        append(method.returnType)
    }
}

context(_: BytecodePatchContext)
internal fun LocatedMethod.mutable() = owner.firstMethod(method)

internal fun BytecodePatchContext.locateMethods(
    predicate: (ClassDef, Method) -> Boolean,
): List<LocatedMethod> = classDefs.flatMap { classDef ->
    classDef.methods.filter { method -> predicate(classDef, method) }
        .map { method -> LocatedMethod(classDef, method) }
}

internal fun List<LocatedMethod>.requireCount(description: String, count: Int): List<LocatedMethod> {
    check(size == count) {
        "Expected $count $description, found $size: ${joinToString { it.signature }}"
    }
    return this
}

internal fun BytecodePatchContext.singleMethod(
    description: String,
    predicate: (ClassDef, Method) -> Boolean,
) = locateMethods(predicate).requireCount(description, 1).single()
