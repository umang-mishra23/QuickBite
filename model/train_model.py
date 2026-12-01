"""Train the tiny on-device QuickBite food-category recommender.

The included data is synthetic teaching/demo data, not real student orders.
Run: python train_model.py
Output: ../app/src/main/res/raw/food_recommender_model.json
"""
import json
import random
from pathlib import Path

from sklearn.tree import DecisionTreeClassifier, _tree

random.seed(42)
features = []
labels = []

for _ in range(1200):
    budget = random.randint(20, 200)
    minutes = random.randint(5, 30)
    hunger = random.randint(1, 5)
    vegetarian = random.randint(0, 1)

    # Synthetic behavior used to demonstrate a reproducible ML pipeline.
    if minutes <= 7:
        category = 0  # QUICK_BITE
    elif hunger >= 4 and budget >= 75 and minutes >= 12:
        category = 2  # FULL_MEAL
    elif budget <= 45 or (hunger <= 2 and minutes <= 12):
        category = 1  # LIGHT_SNACK
    else:
        category = 2 if hunger >= 3 and budget >= 90 else 1

    features.append([budget, minutes, hunger, vegetarian])
    labels.append(category)

model = DecisionTreeClassifier(max_depth=4, min_samples_leaf=12, random_state=42)
model.fit(features, labels)

nodes = []
tree = model.tree_
for index in range(tree.node_count):
    feature = int(tree.feature[index])
    nodes.append({
        "feature": feature,
        "threshold": float(tree.threshold[index]) if feature != _tree.TREE_UNDEFINED else None,
        "left": int(tree.children_left[index]),
        "right": int(tree.children_right[index]),
        "class": int(model.classes_[tree.value[index][0].argmax()]),
    })

payload = {
    "feature_names": ["budget", "minutes", "hunger", "vegetarian"],
    "labels": ["QUICK_BITE", "LIGHT_SNACK", "FULL_MEAL"],
    "training_rows": len(features),
    "training_accuracy_on_synthetic_data": round(float(model.score(features, labels)), 4),
    "nodes": nodes,
}

output = Path(__file__).resolve().parents[1] / "app/src/main/res/raw/food_recommender_model.json"
output.parent.mkdir(parents=True, exist_ok=True)
output.write_text(json.dumps(payload, indent=2), encoding="utf-8")
print(f"Saved {output}")
print(f"Training accuracy on synthetic data: {payload['training_accuracy_on_synthetic_data']:.2%}")
