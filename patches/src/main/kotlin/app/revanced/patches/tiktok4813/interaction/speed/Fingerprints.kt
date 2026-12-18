package app.revanced.patches.tiktok4813.interaction.speed

import app.revanced.patcher.definingClass
import app.revanced.patcher.gettingFirstMethodDeclaratively
import app.revanced.patcher.name
import app.revanced.patcher.patch.BytecodePatchContext
import app.revanced.util.getReference
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.ClassDef
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

private const val AWEME = "Lcom/ss/android/ugc/aweme/feed/model/Aweme;"
private const val BASE_PANEL = "Lcom/ss/android/ugc/aweme/feed/panel/BaseListFragmentPanel;"
private const val PLAYER_CONTROLLER_FIELD =
    "Lcom/ss/android/ugc/aweme/feed/controller/I18nPlayerController;"
private const val PLAYER_CONTROLLER = "/feed/controller/PlayerController;"

internal val BytecodePatchContext.getSpeedMethod by gettingFirstMethodDeclaratively {
    name("onFeedSpeedSelectedEvent")
    definingClass("/BaseListFragmentPanel;")
}

internal data class PlaybackSpeedReferences(
    val awemeGetter: MethodReference,
    val speedValue: MethodReference,
    val speedMultiplier: MethodReference,
    val controllerField: FieldReference,
    val setSpeed: MethodReference,
    val availabilityOwner: ClassDef,
    val availabilityMethod: Method,
)

private fun MethodReference.isFloatAwemeMethod() = returnType == "F" &&
    parameterTypes.map(CharSequence::toString) == listOf(AWEME)

private fun Method.isAvailabilityMethod() = AccessFlags.STATIC.isSet(accessFlags) &&
    returnType == "Z" && parameterTypes.map(CharSequence::toString) == listOf(AWEME) &&
    implementation != null

private fun <T> Collection<T>.exactlyOne(description: String): T {
    check(size == 1) { "Expected one $description, found $size: $this" }
    return single()
}

/** Resolve every R8-named reference from the native speed-selection call graph. */
internal fun BytecodePatchContext.playbackSpeedReferences(): PlaybackSpeedReferences {
    val instructions = getSpeedMethod.implementation!!.instructions.toList()
    val methodReferences = instructions.mapNotNull { it.getReference<MethodReference>() }

    val awemeGetter = methodReferences.filter {
        it.definingClass == BASE_PANEL && it.parameterTypes.isEmpty() && it.returnType == AWEME
    }.distinctBy(MethodReference::toString).exactlyOne("current-Aweme getter")

    val controllerField = instructions.filter { it.opcode == Opcode.IGET_OBJECT }
        .mapNotNull { it.getReference<FieldReference>() }
        .filter { it.type == PLAYER_CONTROLLER_FIELD }
        .distinctBy(FieldReference::toString).exactlyOne("I18n player controller field")

    val setSpeed = methodReferences.filter {
        it.definingClass.endsWith(PLAYER_CONTROLLER) && it.returnType == "V" &&
            it.parameterTypes.map(CharSequence::toString) == listOf("F")
    }.distinctBy(MethodReference::toString).exactlyOne("PlayerController.setSpeed(float)")

    val speedMethods = instructions.filter {
        it.opcode == Opcode.INVOKE_STATIC || it.opcode == Opcode.INVOKE_STATIC_RANGE
    }.mapNotNull { it.getReference<MethodReference>() }
        .filter { it.isFloatAwemeMethod() }
        .distinctBy(MethodReference::toString).toList()
    check(speedMethods.size == 2) {
        "Expected speed value and multiplier calls, found $speedMethods"
    }

    // The value helper shares a class with the availability gate and another float helper.
    // The multiplier lives in a different utility class, so this identifies their roles without names.
    val speedHelpers = speedMethods.mapNotNull { speedMethod ->
        val owner = classDefs.singleOrNull { it.type == speedMethod.definingClass }
            ?: return@mapNotNull null
        val availabilityMethods = owner.methods.filter(Method::isAvailabilityMethod)
        val floatMethods = owner.methods.filter {
            AccessFlags.STATIC.isSet(it.accessFlags) && it.returnType == "F" &&
                it.parameterTypes.map(CharSequence::toString) == listOf(AWEME)
        }
        if (availabilityMethods.size == 1 && floatMethods.size >= 2) {
            Triple(speedMethod, owner, availabilityMethods.single())
        } else {
            null
        }
    }.exactlyOne("speed value helper with its availability gate")

    val (speedValue, availabilityOwner, availabilityMethod) = speedHelpers
    val speedMultiplier = speedMethods.filter { it != speedValue }
        .exactlyOne("speed multiplier")

    return PlaybackSpeedReferences(
        awemeGetter,
        speedValue,
        speedMultiplier,
        controllerField,
        setSpeed,
        availabilityOwner,
        availabilityMethod,
    )
}
