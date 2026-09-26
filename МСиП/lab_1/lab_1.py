import numpy as np
import pandas as pd
import matplotlib.pyplot as plt
from pathlib import Path

OUTPUT_DIR = Path(__file__).resolve().parent

N = 400

S0 = 390
I0 = 10
R0 = 0

beta = 0.0005
gamma = 0.1

steps = 100


def simulate(N, S0, I0, R0, beta, gamma, steps):
    S = np.zeros(steps + 1)
    I = np.zeros(steps + 1)
    R = np.zeros(steps + 1)

    S[0] = S0
    I[0] = I0
    R[0] = R0

    for t in range(steps):
        new_informed = beta * S[t] * I[t]
        new_removed = gamma * I[t]

        S[t + 1] = S[t] - new_informed
        I[t + 1] = I[t] + new_informed - new_removed
        R[t + 1] = R[t] + new_removed

        N_t = S[t + 1] + I[t + 1] + R[t + 1]
        if round(N_t) != N: print(f'{t}: S_t + I_t + R_t != {N_t}')

    return S, I, R


assert S0 + I0 + R0 == N

S, I, R = simulate(N, S0, I0, R0, beta, gamma, steps)
time = np.arange(steps + 1)

base_data = pd.DataFrame({
    "t": time,
    "S": S,
    "I": I,
    "R": R
})

beta_values = [beta / 5, beta / 2, beta, beta * 2, beta * 5]

beta_experiments = []

for value in beta_values:
    S_exp, I_exp, R_exp = simulate(
        N, S0, I0, R0,
        value, gamma,
        steps
    )

    peak_index = np.argmax(I_exp)

    beta_experiments.append({
        "beta": value,
        "gamma": gamma,
        "I0": I0,
        "peak_I": I_exp[peak_index],
        "peak_time": peak_index,
        "final_covered_fraction": (I_exp[-1] + R_exp[-1]) / N
    })

beta_results = pd.DataFrame(beta_experiments)

gamma_values = [gamma / 2, gamma, gamma * 2]

gamma_experiments = []

for value in gamma_values:
    S_exp, I_exp, R_exp = simulate(
        N, S0, I0, R0,
        beta, value,
        steps
    )

    peak_index = np.argmax(I_exp)

    gamma_experiments.append({
        "beta": beta,
        "gamma": value,
        "I0": I0,
        "peak_I": I_exp[peak_index],
        "peak_time": peak_index,
        "final_covered_fraction": (I_exp[-1] + R_exp[-1]) / N
    })

gamma_results = pd.DataFrame(gamma_experiments)

I0_values = [1, 5, 10, 20, 40]

I0_experiments = []

for value in I0_values:
    S0_value = N - value

    S_exp, I_exp, R_exp = simulate(
        N, S0_value, value, 0,
        beta, gamma,
        steps
    )

    peak_index = np.argmax(I_exp)

    I0_experiments.append({
        "beta": beta,
        "gamma": gamma,
        "I0": value,
        "peak_I": I_exp[peak_index],
        "peak_time": peak_index,
        "final_covered_fraction": (I_exp[-1] + R_exp[-1]) / N
    })

I0_results = pd.DataFrame(I0_experiments)

total = S + I + R
deviation = total - N
relative_deviation = np.abs(deviation) / N

max_deviation = np.max(np.abs(deviation))
max_relative_deviation = np.max(relative_deviation)

non_negative = (
    np.all(S >= 0) and
    np.all(I >= 0) and
    np.all(R >= 0)
)

S_i0, I_i0, R_i0 = simulate(
    N, N, 0, 0,
    beta, gamma,
    steps
)

S_beta0, I_beta0, R_beta0 = simulate(
    N, S0, I0, R0,
    0, gamma,
    steps
)

S_gamma1, I_gamma1, R_gamma1 = simulate(
    N, S0, I0, R0,
    beta, 1,
    steps
)

beta_small = 0.0001

S_small, I_small, R_small = simulate(
    N, S0, I0, R0,
    beta_small, gamma,
    steps
)

beta_large = 0.001

S_large, I_large, R_large = simulate(
    N, S0, I0, R0,
    beta_large, gamma,
    steps
)

verification_results = pd.Series({
    "Инвариант": max_relative_deviation <= 1e-6,
    "Неотрицательность": non_negative,
    "I0 = 0": np.allclose(I_i0, 0),
    "beta = 0": np.allclose(S_beta0, S0),
    "gamma = 1": np.all(I_gamma1 >= 0)
})

beta_true = 0.0006
gamma_true = 0.12

S_true, I_true, R_true = simulate(
    N, S0, I0, R0,
    beta_true, gamma_true,
    steps
)

rng = np.random.default_rng(42)

noise_std = 3
noise = rng.normal(0, noise_std, size=len(I_true))
I_observed = np.maximum(I_true + noise, 0)

beta_grid = np.arange(0.0001, 0.0011, 0.0001)
gamma_grid = np.arange(0.05, 0.201, 0.01)

results = []

for beta_candidate in beta_grid:
    for gamma_candidate in gamma_grid:
        S_model, I_model, R_model = simulate(
            N, S0, I0, R0,
            beta_candidate,
            gamma_candidate,
            steps
        )

        mse = np.mean((I_model - I_observed) ** 2)

        results.append({
            "beta": beta_candidate,
            "gamma": gamma_candidate,
            "MSE": mse
        })

results_df = pd.DataFrame(results)
best_result = results_df.loc[results_df["MSE"].idxmin()]

best_beta = best_result["beta"]
best_gamma = best_result["gamma"]

S_best, I_best, R_best = simulate(
    N, S0, I0, R0,
    best_beta,
    best_gamma,
    steps
)

comparison = pd.Series({
    "Истинное beta": beta_true,
    "Найденное beta": best_beta,
    "Ошибка beta": abs(best_beta - beta_true),
    "Истинное gamma": gamma_true,
    "Найденное gamma": best_gamma,
    "Ошибка gamma": abs(best_gamma - gamma_true),
    "MSE": best_result["MSE"],
    "RMSE": np.sqrt(best_result["MSE"])
})

figure_paths = []

plt.figure(figsize=(10, 6))
plt.plot(time, total, label="S(t) + I(t) + R(t)")
plt.axhline(N, linestyle="--", label=f"N = {N}")
plt.xlabel("t")
plt.ylabel("Количество пользователей")
plt.title("Проверка инварианта")
plt.legend()
plt.grid()
path = OUTPUT_DIR / "01_invariant.png"
plt.savefig(path, dpi=300, bbox_inches="tight")
plt.close()
figure_paths.append(path)

plt.figure(figsize=(10, 6))
plt.plot(time, I_observed, "o", markersize=3, label="Наблюдаемые данные")
plt.plot(time, I_true, label="Истинная модель")
plt.plot(time, I_best, label="Модель после подбора")
plt.xlabel("t")
plt.ylabel("I(t)")
plt.title("Сравнение модельной и наблюдаемой траекторий")
plt.legend()
plt.grid()
path = OUTPUT_DIR / "02_validation.png"
plt.savefig(path, dpi=300, bbox_inches="tight")
plt.close()
figure_paths.append(path)

plt.figure(figsize=(10, 6))
plt.bar(verification_results.index, verification_results.astype(int))
plt.yticks([0, 1], ["Не пройдено", "Пройдено"])
plt.ylabel("Результат")
plt.title("Результаты проверок верификации")
plt.xticks(rotation=20)
plt.grid(axis="y")
path = OUTPUT_DIR / "03_verification_results.png"
plt.savefig(path, dpi=300, bbox_inches="tight")
plt.close()
figure_paths.append(path)

plt.figure(figsize=(10, 6))
plt.plot(time, relative_deviation)
plt.axhline(1e-6, linestyle="--", label="Порог 10^-6")
plt.yscale("log")
plt.xlabel("t")
plt.ylabel("Относительное отклонение")
plt.title("Относительная ошибка инварианта")
plt.legend()
plt.grid()
path = OUTPUT_DIR / "04_invariant_error.png"
plt.savefig(path, dpi=300, bbox_inches="tight")
plt.close()
figure_paths.append(path)

beta_results.to_csv(OUTPUT_DIR / "beta_experiments.csv", index=False)
gamma_results.to_csv(OUTPUT_DIR / "gamma_experiments.csv", index=False)
I0_results.to_csv(OUTPUT_DIR / "I0_experiments.csv", index=False)
results_df.sort_values("MSE").to_csv(OUTPUT_DIR / "parameter_search.csv", index=False)

summary = pd.DataFrame({
    "Показатель": [
        "N",
        "S0",
        "I0",
        "R0",
        "beta",
        "gamma",
        "Количество шагов",
        "Максимальное абсолютное отклонение",
        "Максимальное относительное отклонение",
        "Порог верификации",
        "Верификация инварианта",
        "Неотрицательность",
        "Лучшее beta",
        "Лучшее gamma",
        "Минимальная MSE",
        "RMSE"
    ],
    "Значение": [
        N,
        S0,
        I0,
        R0,
        beta,
        gamma,
        steps,
        max_deviation,
        max_relative_deviation,
        1e-6,
        max_relative_deviation <= 1e-6,
        non_negative,
        best_beta,
        best_gamma,
        best_result["MSE"],
        np.sqrt(best_result["MSE"])
    ]
})

summary.to_csv(OUTPUT_DIR / "summary.csv", index=False)

print(f"Результаты сохранены в: {OUTPUT_DIR}")
print()
print(summary.to_string(index=False))
print()
print("Графики:")
for path in figure_paths:
    print(path.name)
