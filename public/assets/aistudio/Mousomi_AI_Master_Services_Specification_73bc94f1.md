# MOUSOMI AI --- MASTER ANDROID SERVICES SPECIFICATION

**Target:** Samsung Galaxy M51, Android 12+ / ARM64\
**Stack:** Kotlin, Jetpack Compose, Material 3, Hilt, Room\
**Purpose:** Consolidated architecture and checklist for the Android
services and system integrations required by Mousomi AI.

## 1. Core principles

-   This is a planning and implementation specification, not proof that
    any service is already implemented.
-   Request sensitive permissions only when the user starts the
    corresponding feature.
-   Explain what will be accessed and why.
-   Keep active capture visible and provide an immediate Stop control.
-   Never secretly capture the screen, microphone, camera,
    notifications, or accessibility events.
-   Never bypass Android permission dialogs, assistant selection,
    background restrictions, or user consent.
-   Use only APIs supported by the device OS and target SDK.
-   Do not keep services running after the task ends.
-   Never hardcode, log, or expose API keys.
-   Preserve the existing project and UI unless a separate approved task
    authorizes changes.

## 2. Service and component inventory

  -----------------------------------------------------------------------------------------------
  Component                        Purpose                Consent /         Priority
                                                          activation        
  -------------------------------- ---------------------- ----------------- ---------------------
  VoiceInteractionService          Integrate with Android User selects      Optional
                                   assistant framework    Mousomi AI        
                                                          through system UI 

  VoiceInteractionSessionService   Create assistant       System/user       Optional
                                   sessions               assistant         
                                                          invocation        

  ASSIST intent entry              Receive supported      System/user       If assistant role
                                   assistant invocation   action            used

  Microphone capture               Capture user-started   Runtime           Core voice
                                   speech                 microphone        
                                                          permission;       
                                                          visible state     

  Speech recognition adapter       Convert speech to text User starts voice Core voice
                                                          input; disclose   
                                                          provider          

  Text-to-speech adapter           Speak responses        User enables      Optional
                                                          voice output      

  Live session coordinator         Coordinate listening,  Explicit Start    Core Live
                                   AI response and        Live action       
                                   optional speech                          

  MediaProjection manager          User-approved screen   Android system    Optional
                                   capture                consent for each  
                                                          session           

  Drawing/annotation UI            Draw over shared       User starts       Core requested
                                   screen                 drawing           feature

  Crop/image preparation worker    Crop selected region   User confirms     Core requested
                                                          selection         feature

  Image analysis adapter           Send approved image to Explicit          Core requested
                                   selected AI provider   Analyze/Send      feature
                                                          action            

  AccessibilityService             Optional assistive     User enables in   Optional/restricted
                                   on-screen interaction  Android Settings  

  NotificationListenerService      Optional notification  User grants       Optional/restricted
                                   features               notification      
                                                          access in         
                                                          Settings          

  Foreground service               Keep eligible          User starts task; Conditional
                                   user-visible ongoing   OS rules apply    
                                   work active                              

  WorkManager                      Deferrable/retryable   App schedules     Recommended
                                   background work        work              

  Room                             Local conversation and App internal      Core storage
                                   settings metadata                        

  Keystore-backed credential store Protect user-entered   User enters key   Core if BYOK
                                   API keys                                 

  Connectivity observer            Detect network state   Normal network    Recommended
                                   for UI/retry handling  access            

  File processing worker           User-requested file    User selects      Optional
                                   import/export          file/action       
  -----------------------------------------------------------------------------------------------

## 3. Assistant framework

If Mousomi AI must be selectable as the Android default assistant,
implement: - `VoiceInteractionService` -
`VoiceInteractionSessionService` - Session implementation and required
manifest metadata - Correct system-mediated assistant/role selection
flow

Requirements: - Show one valid Mousomi AI entry; avoid duplicate
manifest declarations. - "Set as default assistant" must open the real
system flow. - Verify the selected assistant role when the app resumes;
never assume success. - Provide an in-app fallback if the device does
not support the expected behavior.

## 4. Voice input and speech recognition

-   Request `RECORD_AUDIO` only when the user starts microphone
    functionality.
-   Show a clear microphone-active indicator.
-   Stop capture when the user stops or the session ends.
-   Handle permission denial, microphone busy, audio focus loss, network
    errors and provider errors.
-   Create a provider-neutral `SpeechRecognitionProvider` with start,
    stop, cancel, partial transcript, final transcript and error
    callbacks.
-   Do not silently switch providers or paid endpoints.

## 5. Text-to-speech

Keep TTS independent from text chat and speech recognition. - Provide
voice/language selection. - Support start, pause, resume and stop. -
Handle audio focus and lifecycle cleanup. - TTS must be independently
switchable.

## 6. Live Agent coordinator

Use a lifecycle-aware coordinator, not one oversized service.

Responsibilities: 1. Start only after explicit user action. 2. Check
required permissions. 3. Start speech recognition if requested. 4. Send
user-approved input to the configured AI provider. 5. Display the
response. 6. Speak only when TTS is enabled. 7. Coordinate optional
screen sharing. 8. Stop all active components when Live ends.

Required UI states: Idle, Preparing, Permission Required, Listening,
Processing, Responding, Screen Sharing, Paused, Error, Stopping, Ended.

## 7. Screen sharing --- MediaProjection

Required flow: 1. User taps Share Screen. 2. Explain what will be
shared. 3. Launch Android's system screen-capture consent dialog. 4.
Start only after consent. 5. Show visible sharing status and Stop
control. 6. Stop when user ends sharing, projection is revoked, or
session ends. 7. Release projection, virtual display, surface and
image-reader resources.

Follow the target Android version's MediaProjection and
foreground-service requirements. Handle rotation, display-size changes,
app backgrounding, process death and projection revocation. Do not
attempt silent capture or promise access to protected/secure content.

## 8. Neon drawing and selection

Implement drawing as a graphics/UI component, not a privileged
background service.

Components: - Transparent annotation layer - Compose Canvas or suitable
custom drawing view - Pointer/touch handling - Stroke model and paths -
Undo, redo and clear - Selection path and coordinate mapping - Crop
preview and confirmation

Approved palette: - Blue `#287BFF` - Cyan `#00D9FF` - Violet `#873BFF` -
Magenta `#D946EF`

Keep the original screen visible under the transparent drawing layer. Do
not submit a selection until the user confirms.

## 9. Crop and image-analysis pipeline

1.  Receive the user-approved screen frame.
2.  Map drawing coordinates to captured-frame coordinates.
3.  Validate selection bounds.
4.  Crop the selected region.
5.  Show image preview.
6.  Allow cancel or redraw.
7.  Send only the confirmed image to the configured AI provider.
8.  Attach the image to the current conversation.
9.  Release temporary image buffers.

Handle tiny/empty selection, out-of-bounds coordinates, rotation,
density mismatch, large bitmaps, memory pressure, network failure, quota
exhaustion and cancellation. Use bounded bitmap sizes and background
processing. Never upload before confirmation.

## 10. AccessibilityService --- optional and restricted

Do not enable Accessibility merely to imitate another app's UI. Use only
for a clearly defined feature that genuinely requires it.

-   Explain the exact access and actions.
-   User must enable it in Android Settings.
-   Request only necessary event types and capabilities.
-   Never use for hidden monitoring, keylogging, credential collection
    or bypassing app protections.
-   Provide disable instructions.
-   If MediaProjection plus an in-app overlay can meet the requirement,
    prefer that simpler design.
-   Review applicable Android and Google Play policy before
    distribution.

## 11. NotificationListenerService --- optional

Only implement if the user explicitly wants notification
summaries/actions. - Explain that notification content can be
personal. - User grants access in Settings. - Process only data needed
for the requested feature. - Do not forward notification content to an
AI provider by default. - Require clear user action before external
sharing. - Provide disable and local-data deletion controls.

## 12. Foreground services and background work

Use a foreground service only for eligible ongoing user-visible work,
such as an active user-started session where Android permits it. Provide
the correct service type, required permissions, persistent notification
and Stop action.

Use WorkManager for deferrable work such as cleanup, retryable
processing and user-requested file operations.

Never use endless loops, automatic microphone startup, automatic screen
recording, hidden notification monitoring, boot-time restart of
sensitive capture, or foreground services to evade Android limits.

## 13. Storage and security

Room may store conversation metadata, settings, provider/model
identifiers and session metadata.

Avoid saving raw screen captures or voice recordings unless the user
explicitly requests it.

Credential handling: - Use Android Keystore-backed encryption. - Mask
keys in the UI. - Never log keys or include them in crash reports. -
Allow replacement and deletion. - Keep credentials separate from
conversation content.

## 14. Architecture and dependency injection

Use Hilt and separate responsibilities into modules such as: -
`core:common` - `core:ui` - `core:permissions` - `core:security` -
`core:database` - `core:network` - `feature:chat` - `feature:voice` -
`feature:live` - `feature:screenshare` - `feature:drawing` -
`feature:imageanalysis` - `feature:settings`

Suggested interfaces: `AssistantSessionManager`,
`SpeechRecognitionProvider`, `TextToSpeechProvider`,
`ScreenCaptureManager`, `DrawingController`, `SelectionCropper`,
`ImageAnalysisProvider`, `PermissionCoordinator`,
`SecureCredentialStore`.

Keep UI state in ViewModels and collect it lifecycle-aware. Do not put
business logic inside Composables.

## 15. Permissions checklist

Depending on the exact feature and target SDK, review: -
`RECORD_AUDIO` - `CAMERA` - `INTERNET` - `ACCESS_NETWORK_STATE` -
`FOREGROUND_SERVICE` - Applicable foreground-service type permissions -
MediaProjection system consent - Notification-listener access, only if
needed - Accessibility enablement, only if needed - Notification
permission on Android versions where applicable

Do not add every permission automatically. Verify each against the exact
feature and target SDK.

## 16. Error handling

Handle permission denied/revoked, assistant role not selected,
microphone/camera unavailable, MediaProjection revoked, network
unavailable, missing/invalid API key, quota exhaustion, timeout,
oversized image, memory pressure, process recreation, rotation and user
cancellation.

Never show fake success. Never silently switch providers. Offer retry
only when appropriate.

## 17. Testing plan

Target Samsung Galaxy M51, Android 12, ARM64, 4--8 GB RAM class.

Test: 1. Fresh install. 2. Assistant selection and return flow. 3.
Microphone permission granted/denied. 4. Voice start/stop/interruption.
5. Live session start/end. 6. Screen-share consent granted/denied. 7.
Projection revocation. 8. Drawing, undo, redo and clear. 9. Selection
coordinate accuracy. 10. Crop preview and cancel. 11. User-confirmed
image submission. 12. Provider timeout and quota errors. 13. Overlay
expand/minimize/resume. 14. Rotation and keyboard visibility. 15. Memory
pressure and repeated sessions. 16. Backgrounding and process
recreation. 17. Confirm capture stops when session ends.

Use unit tests for coordinators/state machines and real-device tests for
MediaProjection, assistant role, microphone, camera and overlay.

## 18. Implementation order

A. Inspect existing architecture and permissions.\
B. Assistant integration, if required.\
C. Voice input and Live coordinator.\
D. Screen sharing.\
E. Drawing and selection.\
F. Crop and image analysis.\
G. Optional Accessibility and Notification integrations.\
H. Background work and lifecycle cleanup.\
I. Security, reliability and device testing.

Implement and test one stage at a time.

## 19. Acceptance criteria

-   Every sensitive feature requires correct user consent.
-   Active capture is visible.
-   Stop controls work.
-   No sensitive service starts secretly or automatically.
-   No unnecessary permission is requested.
-   No API key is hardcoded or logged.
-   UI remains responsive on target hardware.
-   Resources are released when sessions end.
-   Errors are understandable and recoverable.
-   Unsupported features are identified honestly.

**FINAL INSTRUCTION:** Inspect the existing Mousomi AI project before
changing code. Preserve its existing UI and architecture. Treat this
file as the consolidated service architecture and implementation
checklist. Do not claim a service is implemented until its code and
tests verify it.
