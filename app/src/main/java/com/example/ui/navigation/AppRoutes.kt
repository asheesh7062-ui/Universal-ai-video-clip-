package com.example.ui.navigation

object AppRoutes {
    const val HOME = "home"
    const val PROJECTS = "projects"
    const val SETTINGS = "settings"
    const val CLOUD_BACKUP = "cloud_backup"
    const val TEXT_TO_VIDEO = "text_to_video"
    const val FACE_SWAP = "face_swap"
    const val GAMING_EDITOR = "gaming_editor/{projectId}"
    const val VIDEO_EDITOR = "video_editor/{projectId}"
    const val SUBTITLES_CHAPTERS = "subtitles/{projectId}"
    const val VOICE_STUDIO = "voice_studio/{projectId}"
    const val EXPORT = "export/{projectId}"
    const val SOCIAL_PUBLISH = "social_publish/{projectId}"

    fun gamingEditor(projectId: String) = "gaming_editor/$projectId"
    fun videoEditor(projectId: String) = "video_editor/$projectId"
    fun subtitlesChapters(projectId: String) = "subtitles/$projectId"
    fun voiceStudio(projectId: String) = "voice_studio/$projectId"
    fun export(projectId: String) = "export/$projectId"
    fun socialPublish(projectId: String) = "social_publish/$projectId"
}
