package com.example.core.device

import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.Tool
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

data class PhoneToolExecutionResult(
  val functionName: String,
  val pendingAction: PendingPhoneAction,
  val responseJson: JsonObject,
)

/**
 * Bridges Gemini / Groq native function calling declarations (`prepare_phone_call`, `prepare_sms_message`)
 * to Mousomi's safe, confirmation-gated [PhoneActionController] and [ContactResolver].
 *
 * Security & Play compliance:
 * - Tool calls NEVER place phone calls or send SMS silently in the background.
 * - Always resolves contacts cleanly (or flags ambiguity / READ_CONTACTS / Contact Picker fallback)
 *   and returns a [PendingPhoneAction] requiring explicit user tap in UI.
 */
@Singleton
class PhoneFunctionCallingBridge @Inject constructor(
  private val phoneActionController: PhoneActionController,
) {

  fun executeFunctionCall(
    name: String,
    args: Map<String, JsonElement>,
  ): PhoneToolExecutionResult? {
    val recipientName =
      args["recipient_name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
    val phoneNumber =
      args["phone_number"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
    val messageBody =
      args["message_body"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()

    return when (name) {
      FN_PREPARE_PHONE_CALL -> {
        val label = recipientName.ifBlank { phoneNumber.ifBlank { "Contact" } }
        val initial = phoneActionController.prepareDialNumber(phoneNumber = phoneNumber, contactLabel = label)
        val resolved = phoneActionController.resolveAndPreparePhoneAction(initial)
        PhoneToolExecutionResult(
          functionName = name,
          pendingAction = resolved,
          responseJson = buildToolResponseJson(resolved),
        )
      }
      FN_PREPARE_SMS_MESSAGE -> {
        val label = recipientName.ifBlank { phoneNumber.ifBlank { "Recipient" } }
        val initial =
          phoneActionController.prepareSms(
            phoneNumber = phoneNumber,
            messageBody = messageBody,
            contactLabel = label,
          )
        val resolved = phoneActionController.resolveAndPreparePhoneAction(initial)
        PhoneToolExecutionResult(
          functionName = name,
          pendingAction = resolved,
          responseJson = buildToolResponseJson(resolved),
        )
      }
      else -> null
    }
  }

  private fun buildToolResponseJson(action: PendingPhoneAction): JsonObject =
    buildJsonObject {
      put(
        "status",
        when {
          action.isContactAmbiguous -> "needs_contact_disambiguation"
          action.needsContactsPermission -> "needs_contacts_permission_or_picker"
          action.targetNumber.isBlank() -> "needs_phone_number_or_contact_pick"
          else -> "awaiting_user_confirmation"
        },
      )
      put("action_type", action.type.name)
      put("display_label", action.displayLabel)
      put("resolved_number", action.targetNumber)
      if (action.messageBody.isNotBlank()) {
        put("message_body", action.messageBody)
      }
      put("candidate_count", action.candidateContacts.size)
      put("summary", action.summary)
      put("requires_user_tap_in_ui", true)
    }

  companion object {
    const val FN_PREPARE_PHONE_CALL = "prepare_phone_call"
    const val FN_PREPARE_SMS_MESSAGE = "prepare_sms_message"

    fun firebaseDeclarations(): List<FunctionDeclaration> =
      listOf(
        FunctionDeclaration(
          name = FN_PREPARE_PHONE_CALL,
          description =
            "Prepare the Android Phone Dialer to call a person or phone number. Looks up contacts if recipient_name is given, and opens a confirmation card for the user to tap before dialing.",
          parameters =
            mapOf(
              "recipient_name" to Schema.string("Contact name to call (for example 'Maa' or 'Dr. Sen')."),
              "phone_number" to Schema.string("Explicit phone number digits if the user provided one."),
            ),
          optionalParameters = listOf("recipient_name", "phone_number"),
        ),
        FunctionDeclaration(
          name = FN_PREPARE_SMS_MESSAGE,
          description =
            "Prepare the Android SMS composer with a recipient and drafted text message. Looks up contacts if recipient_name is given, and shows a confirmation card for the user to approve before opening Messages.",
          parameters =
            mapOf(
              "recipient_name" to Schema.string("Contact name to text."),
              "phone_number" to Schema.string("Explicit phone number digits if known."),
              "message_body" to Schema.string("The exact SMS message text to pre-fill."),
            ),
          optionalParameters = listOf("recipient_name", "phone_number"),
        ),
      )

    fun firebaseTool(): Tool = Tool.functionDeclarations(firebaseDeclarations())

    fun restFunctionDeclarationsJson(): List<JsonObject> =
      listOf(
        buildJsonObject {
          put("name", FN_PREPARE_PHONE_CALL)
          put(
            "description",
            "Prepare the Android Phone Dialer to call a person or phone number with a confirmation card.",
          )
          putJsonObject("parameters") {
            put("type", "OBJECT")
            putJsonObject("properties") {
              putJsonObject("recipient_name") {
                put("type", "STRING")
                put("description", "Contact name to call.")
              }
              putJsonObject("phone_number") {
                put("type", "STRING")
                put("description", "Explicit phone number digits.")
              }
            }
          }
        },
        buildJsonObject {
          put("name", FN_PREPARE_SMS_MESSAGE)
          put(
            "description",
            "Prepare the Android SMS composer to text a contact or phone number with a confirmation card.",
          )
          putJsonObject("parameters") {
            put("type", "OBJECT")
            putJsonObject("properties") {
              putJsonObject("recipient_name") {
                put("type", "STRING")
                put("description", "Contact name to text.")
              }
              putJsonObject("phone_number") {
                put("type", "STRING")
                put("description", "Explicit phone number digits.")
              }
              putJsonObject("message_body") {
                put("type", "STRING")
                put("description", "Draft SMS text message.")
              }
            }
            put("required", JsonArray(listOf(JsonPrimitive("message_body"))))
          }
        },
      )

    fun groqToolsJson(): List<JsonObject> =
      listOf(
        buildJsonObject {
          put("type", "function")
          putJsonObject("function") {
            put("name", FN_PREPARE_PHONE_CALL)
            put("description", "Prepare the Android Phone Dialer to call a person or phone number.")
            putJsonObject("parameters") {
              put("type", "object")
              putJsonObject("properties") {
                putJsonObject("recipient_name") {
                  put("type", "string")
                  put("description", "Contact name to call.")
                }
                putJsonObject("phone_number") {
                  put("type", "string")
                  put("description", "Explicit phone number digits.")
                }
              }
            }
          }
        },
        buildJsonObject {
          put("type", "function")
          putJsonObject("function") {
            put("name", FN_PREPARE_SMS_MESSAGE)
            put("description", "Prepare the Android SMS composer with a recipient and message draft.")
            putJsonObject("parameters") {
              put("type", "object")
              putJsonObject("properties") {
                putJsonObject("recipient_name") {
                  put("type", "string")
                  put("description", "Contact name to text.")
                }
                putJsonObject("phone_number") {
                  put("type", "string")
                  put("description", "Explicit phone number digits.")
                }
                putJsonObject("message_body") {
                  put("type", "string")
                  put("description", "Draft SMS message body.")
                }
              }
              put("required", JsonArray(listOf(JsonPrimitive("message_body"))))
            }
          }
        },
      )
  }
}
