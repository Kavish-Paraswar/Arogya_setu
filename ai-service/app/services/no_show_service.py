"""No-show risk scoring for upcoming appointments.

Rows carry no identities: only lead time, weekday, prior rates, first-visit and specialization id.
With at least NO_SHOW_MIN_TRAINING_ROWS labelled rows containing both outcomes, a small logistic regression is
trained per request; otherwise a transparent heuristic is used and the response says so.
"""
from app.core.config import Settings, get_settings
from app.schemas.ml import AppointmentFeatures, NoShowRequest, NoShowResponse, NoShowScore


def _level(risk: float, settings: Settings) -> str:
    if risk >= settings.no_show_high_threshold:
        return "HIGH"
    if risk >= settings.no_show_medium_threshold:
        return "MEDIUM"
    return "LOW"


def heuristic_risk(row: AppointmentFeatures, settings: Settings | None = None) -> float:
    s = settings or get_settings()
    risk = s.no_show_base_risk + s.no_show_prior_no_show_weight * row.priorNoShowRate
    risk += s.no_show_prior_cancel_weight * row.priorCancelRate
    risk += s.no_show_long_lead_weight if row.leadDays > s.no_show_long_lead_days else 0.0
    risk += s.no_show_first_visit_weight if row.firstVisit else 0.0
    return round(min(max(risk, 0.0), s.no_show_max_risk), 3)


def _vector(row: AppointmentFeatures, specializations: list[int]) -> list[float]:
    base = [min(row.leadDays, 90.0) / 90.0, 1.0 if row.weekday >= 5 else 0.0,
            row.priorNoShowRate, row.priorCancelRate, 1.0 if row.firstVisit else 0.0]
    return base + [1.0 if row.specializationId == s else 0.0 for s in specializations]


def score(request: NoShowRequest, settings: Settings | None = None) -> NoShowResponse:
    settings = settings or get_settings()
    labels = [row.noShow for row in request.history]
    if len(request.history) < settings.no_show_min_training_rows or len(set(labels)) < 2:
        return NoShowResponse(
            method="heuristic",
            trainedOn=len(request.history),
            scores=[NoShowScore(id=row.id, risk=(r := heuristic_risk(row, settings)), level=_level(r, settings))
                    for row in request.upcoming],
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
            scores.append(NoShowScore(id=row.id, risk=risk, level=_level(risk, settings)))
    return NoShowResponse(method="logistic_regression", trainedOn=len(request.history), scores=scores)
