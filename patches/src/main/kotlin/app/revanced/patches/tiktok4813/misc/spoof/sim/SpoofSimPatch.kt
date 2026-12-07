package app.revanced.patches.tiktok4813.misc.spoof.sim

import app.revanced.patcher.extensions.addInstructions
import app.revanced.patcher.extensions.getInstruction
import app.revanced.patcher.extensions.replaceInstruction
import app.revanced.patcher.firstMethod
import app.revanced.patcher.patch.bytecodePatch
import app.revanced.patcher.patch.stringOption
import app.revanced.patches.tiktok4813.misc.extension.sharedExtensionPatch
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.formats.Instruction35c
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

private const val EXTENSION_CLASS = "Lapp/revanced/extension/tiktok/spoof/sim/SpoofSimPatch;"

@Suppress("unused")
val sIMSpoofPatch = bytecodePatch(
    name = "SIM spoof (48.1.3)",
    description = "Spoofs the information which is retrieved from the SIM card.",
    use = false,
) {
    val countryIsoOption = stringOption(
        key = "countryIso",
        default = "us",
        title = "Country ISO",
        description = "Two-letter lowercase ISO country code, for example us or nl.",
        required = true,
    ) { it!!.matches(Regex("[a-z]{2}")) }

    val mccMncOption = stringOption(
        key = "mccMnc",
        default = "310160",
        title = "MCC-MNC",
        description = "Five- or six-digit SIM/network operator code.",
        required = true,
    ) { it!!.matches(Regex("[0-9]{5,6}")) }

    val operatorNameOption = stringOption(
        key = "operatorName",
        default = "T-Mobile",
        title = "Operator name",
        description = "SIM/network operator display name.",
        required = true,
    ) { it!!.matches(Regex("[A-Za-z0-9 ._-]{1,32}")) }

    dependsOn(sharedExtensionPatch)

    compatibleWith(
        "com.ss.android.ugc.trill",
        "com.zhiliaoapp.musically",
    )

    apply {
        println("RVStage: SIM spoof scanning TelephonyManager calls")
        // Selecting this patch is the opt-in. Replace only our own extension
        // constants; no runtime Settings fingerprint or persisted toggle is needed.
        val optionByMethod = mapOf(
            "getCountryIso" to countryIsoOption.value!!,
            "getOperator" to mccMncOption.value!!,
            "getOperatorName" to operatorNameOption.value!!,
        )
        val extensionClass = classDefs.first { it.type == EXTENSION_CLASS }
        optionByMethod.forEach { (methodName, value) ->
            val method = extensionClass.methods.first { it.name == methodName }
            with(extensionClass.firstMethod(method)) {
                // The first string is the early-context diagnostic label; the
                // last one is the configured value returned by this getter.
                val valueIndex = implementation!!.instructions.indexOfLast {
                    it.opcode == Opcode.CONST_STRING
                }
                check(valueIndex >= 0) { "Extension constant not found: $methodName" }

                val valueInstruction = getInstruction(valueIndex)
                val register = (valueInstruction as OneRegisterInstruction).registerA
                replaceInstruction(valueIndex, "const-string v$register, \"$value\"")
            }
        }

        val replacements = hashMapOf(
            "getSimCountryIso" to "getCountryIso",
            "getNetworkCountryIso" to "getCountryIso",
            "getSimOperator" to "getOperator",
            "getNetworkOperator" to "getOperator",
            "getSimOperatorName" to "getOperatorName",
            "getNetworkOperatorName" to "getOperatorName",
        )

        // Find all api call to check sim information.
        val matchedReplacements = mutableSetOf<String>()
        buildMap {
            classDefs.forEach { classDef ->
                classDef.methods.let { methods ->
                    buildMap methodList@{
                        methods.forEach methods@{ method ->
                            with(method.implementation?.instructions ?: return@methods) {
                                ArrayDeque<Pair<Int, String>>().also { patchIndices ->
                                    this.forEachIndexed { index, instruction ->
                                        if (instruction.opcode != Opcode.INVOKE_VIRTUAL) return@forEachIndexed

                                        val methodRef =
                                            (instruction as Instruction35c).reference as MethodReference
                                        if (methodRef.definingClass != "Landroid/telephony/TelephonyManager;") return@forEachIndexed

                                        replacements[methodRef.name]?.let { replacement ->
                                            matchedReplacements += replacement
                                            patchIndices.add(index to replacement)
                                        }
                                    }
                                }.also { if (it.isEmpty()) return@methods }.let { patches ->
                                    put(method, patches)
                                }
                            }
                        }
                    }
                }.also { if (it.isEmpty()) return@forEach }.let { methodPatches ->
                    put(classDef, methodPatches)
                }
            }
        }.forEach { (classDef, methods) ->
            methods.forEach { (method, patches) ->
                with(classDef.firstMethod(method)) {
                    while (!patches.isEmpty()) {
                        val (index, replacement) = patches.removeLast()

                        val resultReg = getInstruction<OneRegisterInstruction>(index + 1).registerA

                        // Patch Android API and return fake sim information.
                        addInstructions(
                            index + 2,
                            """
                                invoke-static {v$resultReg}, Lapp/revanced/extension/tiktok/spoof/sim/SpoofSimPatch;->$replacement(Ljava/lang/String;)Ljava/lang/String;
                                move-result-object v$resultReg
                            """,
                        )
                    }
                }
            }
        }

        check("getCountryIso" in matchedReplacements) {
            "No TelephonyManager country ISO calls were patched"
        }
        check("getOperator" in matchedReplacements) {
            "No TelephonyManager MCC-MNC calls were patched"
        }
        println("RVStage: SIM spoof finished")
    }
}
