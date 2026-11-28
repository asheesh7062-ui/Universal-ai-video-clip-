package com.example.data.remote

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiStudioRepository"

data class AiSubtitleSuggestion(
    val startMs: Long,
    val endMs: Long,
    val text: String
)

data class AiChapterSuggestion(
    val timestampMs: Long,
    val title: String
)

data class AiAutoEditPlan(
    val recommendedTrimStartMs: Long,
    val recommendedTrimEndMs: Long,
    val filterPreset: String,
    val transitionPreset: String,
    val brightness: Float,
    val contrast: Float,
    val saturation: Float,
    val overlayText: String,
    val musicMood: String,
    val summary: String
)

data class AiGamingHighlight(
    val label: String,
    val startMs: Long,
    val endMs: Long,
    val effectSuggestion: String,
    val hypeCaption: String
)

data class AiTextToVideoPlan(
    val sceneTitle: String,
    val narrationScript: String,
    val cameraMovement: String,
    val visualPrompt: String,
    val recommendedDurationSec: Int,
    val filterPreset: String
)

data class AiSocialSeo(
    val title: String,
    val description: String,
    val hashtags: List<String>
)

class AiStudioRepository {

    private val subtitleModel by lazy {
        val schema = Schema.obj(
            properties = mapOf(
                "subtitles" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "startMs" to Schema.integer("Start timestamp in milliseconds"),
                            "endMs" to Schema.integer("End timestamp in milliseconds"),
                            "text" to Schema.string("Short crisp caption line")
                        )
                    )
                ),
                "chapters" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "timestampMs" to Schema.integer("Chapter start timestamp in milliseconds"),
                            "title" to Schema.string("Short chapter title")
                        )
                    )
                )
            )
        )
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
            }
        )
    }

    private val autoEditModel by lazy {
        val schema = Schema.obj(
            properties = mapOf(
                "recommendedTrimStartMs" to Schema.integer("Recommended trim start in ms"),
                "recommendedTrimEndMs" to Schema.integer("Recommended trim end in ms"),
                "filterPreset" to Schema.enumeration(
                    values = listOf("Original", "Cinema Teal", "Cyber Neon", "Warm Sunset", "Noir Mono", "Vivid HDR"),
                    description = "Best matching color preset"
                ),
                "transitionPreset" to Schema.enumeration(
                    values = listOf("Crossfade", "Zoom Glitch", "Whip Pan", "Flash Cut", "Slide Up"),
                    description = "Best transition style"
                ),
                "brightness" to Schema.double("Brightness between -0.3 and 0.3"),
                "contrast" to Schema.double("Contrast between 0.8 and 1.5"),
                "saturation" to Schema.double("Saturation between 0.5 and 1.6"),
                "overlayText" to Schema.string("Punchy short hook text for overlay"),
                "musicMood" to Schema.string("Recommended background track vibe"),
                "summary" to Schema.string("2-sentence explanation of the smart cut & grade plan")
            )
        )
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
            }
        )
    }

    private val gamingModel by lazy {
        val schema = Schema.obj(
            properties = mapOf(
                "highlights" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "label" to Schema.string("Highlight title e.g. 1v4 Clutch"),
                            "startMs" to Schema.integer("Highlight start ms"),
                            "endMs" to Schema.integer("Highlight end ms"),
                            "effectSuggestion" to Schema.string("Gaming effect e.g. Slow-Mo + Bass Drop"),
                            "hypeCaption" to Schema.string("Short viral Shorts/Reels hook caption")
                        )
                    )
                )
            )
        )
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
            }
        )
    }

    private val textToVideoStoryModel by lazy {
        val schema = Schema.obj(
            properties = mapOf(
                "sceneTitle" to Schema.string("Short cinematic clip title"),
                "narrationScript" to Schema.string("Voiceover narration script for this clip"),
                "cameraMovement" to Schema.string("Camera motion direction e.g. Slow dolly push-in"),
                "visualPrompt" to Schema.string("Detailed photorealistic visual prompt for generating the hero video keyframe"),
                "recommendedDurationSec" to Schema.integer("Recommended clip length in seconds between 5 and 30"),
                "filterPreset" to Schema.enumeration(
                    values = listOf("Original", "Cinema Teal", "Cyber Neon", "Warm Sunset", "Noir Mono", "Vivid HDR")
                )
            )
        )
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
            }
        )
    }

    private val socialSeoModel by lazy {
        val schema = Schema.obj(
            properties = mapOf(
                "title" to Schema.string("High-CTR video title under 90 chars"),
                "description" to Schema.string("Engaging SEO description with call to action"),
                "hashtags" to Schema.array(Schema.string("Hashtag starting with #"))
            )
        )
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
            }
        )
    }

    private val voiceScriptModel by lazy {
        Firebase.ai.generativeModel(modelName = "gemini-3.8-flash")
    }

    private fun imageGenModel(aspectRatio: String) = Firebase.ai.generativeModel(
        modelName = "gemini-nano-banana-2.1",
        generationConfig = generationConfig {
            responseModalities = listOf(ResponseModality.IMAGE)
            imageConfig = ImageConfig.builder()
                .setAspectRatio(
                    when (aspectRatio) {
                        "9:16" -> AspectRatio.PORTRAIT_9x16
                        "16:9" -> AspectRatio.LANDSCAPE_16x9
                        "4:5" -> AspectRatio.PORTRAIT_3x4
                        else -> AspectRatio.SQUARE_1x1
                    }
                )
                .setImageSize(ImageSize.SIZE_1K)
                .build()
        }
    )

    private val faceSwapModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    suspend fun generateSubtitlesAndChapters(
        topicOrScript: String,
        durationMs: Long,
        languageCode: String
    ): Result<Pair<List<AiSubtitleSuggestion>, List<AiChapterSuggestion>>> {
        return try {
            val langLabel = if (languageCode == "hi") "Hindi (Devanagari script)" else "English"
            val prompt = """
                Create synchronized video subtitles (5 to 8 cues) and 3 to 4 video chapters in $langLabel
                for a video of total duration ${durationMs}ms.
                Video topic/context: $topicOrScript
                Ensure startMs < endMs and all timestamps are within 0..$durationMs.
            """.trimIndent()
            val response = withTimeout(60_000L) { subtitleModel.generateContent(prompt) }
            val json = JSONObject(response.text ?: throw IllegalStateException("Empty AI response"))
            val subsArr = json.getJSONArray("subtitles")
            val subs = (0 until subsArr.length()).map { i ->
                val obj = subsArr.getJSONObject(i)
                AiSubtitleSuggestion(
                    startMs = obj.optLong("startMs", i * 3000L).coerceIn(0L, durationMs),
                    endMs = obj.optLong("endMs", (i + 1) * 3000L).coerceIn(500L, durationMs),
                    text = obj.optString("text", "")
                )
            }.filter { it.text.isNotBlank() }

            val chapArr = json.getJSONArray("chapters")
            val chaps = (0 until chapArr.length()).map { i ->
                val obj = chapArr.getJSONObject(i)
                AiChapterSuggestion(
                    timestampMs = obj.optLong("timestampMs", i * 8000L).coerceIn(0L, durationMs),
                    title = obj.optString("title", "Chapter ${i + 1}")
                )
            }.filter { it.title.isNotBlank() }

            Result.success(subs to chaps)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Subtitles generation timed out", e)
            Result.failure(Exception("AI caption generation timed out after 60 seconds. Please retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Subtitles generation failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateAutoEditPlan(
        projectTitle: String,
        mode: String,
        durationMs: Long,
        userGoal: String,
        languageCode: String
    ): Result<AiAutoEditPlan> {
        return try {
            val langHint = if (languageCode == "hi") "Write summary and overlayText in Hindi or Hinglish." else "Write summary and overlayText in crisp English."
            val prompt = """
                You are a senior mobile video editor. Create an Auto Video Edit & Smart Cut plan.
                Project: "$projectTitle", Mode: $mode, Total Duration: ${durationMs}ms.
                Creator goal: $userGoal
                $langHint
                Keep recommendedTrimStartMs >= 0 and recommendedTrimEndMs <= $durationMs.
            """.trimIndent()
            val response = withTimeout(60_000L) { autoEditModel.generateContent(prompt) }
            val json = JSONObject(response.text ?: throw IllegalStateException("Empty AI response"))
            val trimStart = json.optLong("recommendedTrimStartMs", 0L).coerceIn(0L, (durationMs - 1000L).coerceAtLeast(0L))
            val trimEnd = json.optLong("recommendedTrimEndMs", durationMs).coerceIn(trimStart + 1000L, durationMs.coerceAtLeast(1000L))
            Result.success(
                AiAutoEditPlan(
                    recommendedTrimStartMs = trimStart,
                    recommendedTrimEndMs = trimEnd,
                    filterPreset = json.optString("filterPreset", "Cinema Teal"),
                    transitionPreset = json.optString("transitionPreset", "Crossfade"),
                    brightness = json.optDouble("brightness", 0.05).toFloat().coerceIn(-0.5f, 0.5f),
                    contrast = json.optDouble("contrast", 1.1).toFloat().coerceIn(0.5f, 2.0f),
                    saturation = json.optDouble("saturation", 1.15).toFloat().coerceIn(0.0f, 2.0f),
                    overlayText = json.optString("overlayText", projectTitle),
                    musicMood = json.optString("musicMood", "Lo-Fi Beat"),
                    summary = json.optString("summary", "Smart cut and color grading applied.")
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Auto-edit plan timed out", e)
            Result.failure(Exception("Auto-edit analysis timed out after 60s. Try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Auto-edit plan failed", e)
            Result.failure(e)
        }
    }

    suspend fun detectGamingHighlights(
        gameTitle: String,
        gameplayNotes: String,
        durationMs: Long
    ): Result<List<AiGamingHighlight>> {
        return try {
            val prompt = """
                Analyze this gaming clip and propose 3 to 4 viral Shorts/Reels highlight cuts.
                Game: $gameTitle
                Gameplay description: $gameplayNotes
                Total duration: ${durationMs}ms
                Return tight action cut intervals within 0..$durationMs with dynamic effect suggestions and hype captions.
            """.trimIndent()
            val response = withTimeout(60_000L) { gamingModel.generateContent(prompt) }
            val json = JSONObject(response.text ?: throw IllegalStateException("Empty AI response"))
            val arr = json.getJSONArray("highlights")
            val list = (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                val s = obj.optLong("startMs", i * 5000L).coerceIn(0L, durationMs)
                val e = obj.optLong("endMs", (s + 8000L).coerceAtMost(durationMs)).coerceAtLeast((s + 1000L).coerceAtMost(durationMs))
                AiGamingHighlight(
                    label = obj.optString("label", "Highlight #${i + 1}"),
                    startMs = s,
                    endMs = e,
                    effectSuggestion = obj.optString("effectSuggestion", "Velocity Slow-Mo + RGB Shake"),
                    hypeCaption = obj.optString("hypeCaption", "UNREAL PLAY!")
                )
            }
            Result.success(list)
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("Gaming highlight detection timed out."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gaming highlights failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateTextToVideoScene(
        userPrompt: String,
        style: String,
        aspectRatio: String
    ): Result<Pair<AiTextToVideoPlan, Bitmap>> {
        return try {
            val storyPrompt = """
                Design a cinematic AI video scene for Text-to-Video generation.
                User prompt: $userPrompt
                Visual style: $style
                Aspect ratio: $aspectRatio
                Provide a vivid visualPrompt suitable for generating a high-definition cinematic video frame.
            """.trimIndent()
            val planResp = withTimeout(60_000L) { textToVideoStoryModel.generateContent(storyPrompt) }
            val json = JSONObject(planResp.text ?: throw IllegalStateException("Empty storyboard response"))
            val plan = AiTextToVideoPlan(
                sceneTitle = json.optString("sceneTitle", "AI Scene"),
                narrationScript = json.optString("narrationScript", userPrompt),
                cameraMovement = json.optString("cameraMovement", "Smooth cinematic pan"),
                visualPrompt = json.optString("visualPrompt", "$userPrompt, $style, cinematic lighting, ultra detailed"),
                recommendedDurationSec = json.optInt("recommendedDurationSec", 10).coerceIn(5, 30),
                filterPreset = json.optString("filterPreset", "Cinema Teal")
            )

            val imgResp = withTimeout(60_000L) {
                imageGenModel(aspectRatio).generateContent(
                    "Cinematic film still, $style style: ${plan.visualPrompt}. High detail, dramatic composition, no text or watermarks."
                )
            }
            val bitmap = imgResp.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()?.image
                ?: throw IllegalStateException("Image model did not return a visual frame.")

            Result.success(plan to bitmap)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Text-to-video generation timed out", e)
            Result.failure(Exception("Scene generation timed out after 60s. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Text-to-video generation failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateFaceSwapComposite(
        sourceFaceBitmap: Bitmap,
        targetSceneBitmap: Bitmap,
        styleInstruction: String
    ): Result<Bitmap> {
        return try {
            val response = withTimeout(60_000L) {
                faceSwapModel.generateContent(
                    content {
                        image(sourceFaceBitmap)
                        image(targetSceneBitmap)
                        text(
                            "Create a seamless photorealistic portrait composite placing the facial identity and expression from the first photo naturally onto the subject in the second scene photo. Match lighting, skin tone, angle, and color grading naturally. Extra direction: ${styleInstruction.ifBlank { "Natural studio lighting" }}"
                        )
                    }
                )
            }
            val bitmap = response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()?.image
                ?: throw IllegalStateException("AI Face Swap returned no output image.")
            Result.success(bitmap)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Face swap timed out", e)
            Result.failure(Exception("AI Face Swap timed out after 60 seconds. Please retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Face swap failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateVoiceoverScript(
        topic: String,
        tone: String,
        languageCode: String
    ): Result<String> {
        return try {
            val lang = if (languageCode == "hi") "Hindi (Devanagari)" else "English"
            val prompt = "Write a punchy, natural 35-word voiceover narration script in $lang with a $tone tone for a short video about: $topic. Output ONLY the spoken script text."
            val resp = withTimeout(45_000L) { voiceScriptModel.generateContent(prompt) }
            val text = resp.text?.trim()
            if (text.isNullOrBlank()) Result.failure(Exception("Empty voiceover script returned."))
            else Result.success(text)
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("Voice script generation timed out."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Voice script generation failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateSocialSeo(
        projectTitle: String,
        platform: String,
        notes: String,
        languageCode: String
    ): Result<AiSocialSeo> {
        return try {
            val lang = if (languageCode == "hi") "Hindi / Hinglish" else "English"
            val prompt = """
                Optimize video metadata for $platform in $lang.
                Project title: $projectTitle
                Context/notes: ${notes.ifBlank { "Creative edited video clip" }}
                Generate an attention-grabbing title (<= 90 chars), engaging description, and 6 relevant hashtags.
            """.trimIndent()
            val resp = withTimeout(45_000L) { socialSeoModel.generateContent(prompt) }
            val json = JSONObject(resp.text ?: throw IllegalStateException("Empty SEO response"))
            val tagsArr = json.getJSONArray("hashtags")
            val tags = (0 until tagsArr.length()).map { tagsArr.getString(it) }.take(15)
            Result.success(
                AiSocialSeo(
                    title = json.optString("title", projectTitle).take(100),
                    description = json.optString("description", "").take(2000),
                    hashtags = tags
                )
            )
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("SEO generation timed out."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "SEO generation failed", e)
            Result.failure(e)
        }
    }
}
