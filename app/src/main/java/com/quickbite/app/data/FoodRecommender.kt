package com.quickbite.app.data

import android.content.Context
import org.json.JSONObject

/** Runs the small decision-tree model exported from model/train_model.py. */
class FoodRecommender(context: Context) {
    private val labels: List<String>
    private val nodes: List<TreeNode>

    init {
        val json = context.resources.openRawResource(com.quickbite.app.R.raw.food_recommender_model)
            .bufferedReader().use { it.readText() }
        val root = JSONObject(json)
        val labelArray = root.getJSONArray("labels")
        labels = List(labelArray.length()) { labelArray.getString(it) }
        val nodeArray = root.getJSONArray("nodes")
        nodes = List(nodeArray.length()) { i ->
            val node = nodeArray.getJSONObject(i)
            TreeNode(
                feature = node.getInt("feature"),
                threshold = if (node.isNull("threshold")) 0.0 else node.getDouble("threshold"),
                left = node.getInt("left"),
                right = node.getInt("right"),
                predictedClass = node.getInt("class")
            )
        }
    }

    fun predict(budget: Int, availableMinutes: Int, hunger: Int, vegetarian: Boolean): String {
        val features = doubleArrayOf(budget.toDouble(), availableMinutes.toDouble(), hunger.toDouble(), if (vegetarian) 1.0 else 0.0)
        var index = 0
        repeat(nodes.size + 1) {
            val node = nodes[index]
            if (node.feature < 0) return labels[node.predictedClass]
            index = if (features[node.feature] <= node.threshold) node.left else node.right
        }
        return labels[nodes.first().predictedClass]
    }

    private data class TreeNode(
        val feature: Int,
        val threshold: Double,
        val left: Int,
        val right: Int,
        val predictedClass: Int
    )
}

fun recommendedItem(
    prediction: String,
    budget: Int,
    vegetarian: Boolean,
    menu: List<FoodItem>
): FoodItem? {
    val targetCategory = when (prediction) {
        "QUICK_BITE", "LIGHT_SNACK" -> "Snacks"
        else -> "Meals"
    }
    val eligible = menu.filter { (!vegetarian || it.isVegetarian) && it.price <= budget }
    return eligible.filter { it.category == targetCategory }.minByOrNull { it.prepMinutes }
        ?: eligible.minByOrNull { it.prepMinutes }
        ?: menu.filter { !vegetarian || it.isVegetarian }.minByOrNull { it.price }
}
