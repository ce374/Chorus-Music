package app.slashw.music.models

import com.music.innertube.models.YTItem
import app.slashw.music.db.entities.LocalItem

data class SimilarRecommendation(
    val title: LocalItem,
    val items: List<YTItem>,
)
