"""No-show risk scoring for upcoming appointments.

Rows carry no identities: only lead time, weekday, prior rates, first-visit and specialization id.
With at least MIN_TRAINING_ROWS labelled rows containing both outcomes, a small logistic regression is
trained per request; otherwise a transparent heuristic is used and the response says so.
"""
from app.schemas.ml import AppointmentFeatures, NoShowRequest, NoShowResponse, NoShowScore

MIN_TRAINING_ROWS = 50


def _level(risk: float) -> str:
    if risk >= 0.6:
        return "HIGH"
    if risk >= 0.3:
        return "MEDIUM"
    return "LOW"


def heuristic_risk(row: AppointmentFeatures) -> float:
    risk = 0.1 + 0.5 * row.priorNoShowRate + 0.2 * row.priorCancelRate
    risk += 0.1 if row.leadDays > 14 else 0.0
    risk += 0.1 if row.firstVisit else 0.0
    return round(min(max(risk, 0.0), 0.95), 3)


def _vector(row: AppointmentFeatures, specializations: list[int]) -> list[float]:
    base = [min(row.leadDays, 90.0) / 90.0, 1.0 if row.weekday >= 5 else 0.0,
            row.priorNoShowRate, row.priorCancelRate, 1.0 if row.firstVisit else 0.0]
    return base + [1.0 if row.specializationId == s else 0.0 for s in specializations]


def score(request: NoShowRequest) -> NoShowResponse:
    labels = [row.noShow for row in request.history]
    if len(request.history) < MIN_TRAINING_ROWS or len(set(labels)) < 2:
        return NoShowResponse(
            method="heuristic",
            trainedOn=len(request.history),
            scores=[NoShowScore(id=row.id, risk=(r := heuristic_risk(row)), level=_level(r)) for row in request.upcoming],
        )

    from sklearn.linear_model import LogisticRegression

    specializations = sorted({row.specializationId for row in request.history if row.specializationId is not None})[:20]
    model = LogisticRegression(max_iter=1000, class_weight="balanced")
    model.fit([_vector(row, specializations) for row in request.history], [int(label) for label in labels])
    scores = []
    if request.upcoming:
        probabilities = model.predict_proba([_vector(row, specializations) for row in request.upcoming])[:, 1]
        for row, probability in zip(request.upcoming, probabilities):
            risk = round(float(probability), 3)
            scores.append(NoShowScore(id=row.id, risk=risk, level=_level(risk)))
    return NoShowResponse(method="logistic_regression", trainedOn=len(request.history), scores=scores)
