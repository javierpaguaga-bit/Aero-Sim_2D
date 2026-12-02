# 🚀 AeroSim 2D — Simulador Balístico y de Cinemática

![Java](https://img.shields.io/badge/Java-JDK%208%2B-orange?logo=openjdk)
![GUI](https://img.shields.io/badge/GUI-Java%20Swing%20%2F%20Graphics2D-blue)
![License](https://img.shields.io/badge/License-MIT-green)

**AeroSim 2D** es un simulador interactivo de física en dos dimensiones enfocado en el estudio y visualización del **movimiento parabólico**. Está desarrollado íntegramente en **Java puro** (Swing y AWT/Graphics2D), sin librerías externas, pensado tanto para uso educativo como para servir de base en motores físicos 2D.

> 📸 *(Tip: Sube una captura de pantalla del programa funcionando como `screenshot.png` en tu repo para que se vea aquí).*
> ![Vista previa de AeroSim 2D](screenshot.png)

---

## ✨ Características principales

- **Cinemática 2D exacta:** Cálculo analítico de trayectoria ideal (alcance, altura máxima, tiempo de vuelo y componentes de velocidad).
- **Resistencia del aire opcional:** Simulación numérica con subpasos para rozamiento cuadrático ($\vec{a}_d = -c |\vec{v}| \vec{v}$), permitiendo superponer y comparar la parábola ideal frente a la real.
- **Entornos multiplanetarios:** Selector rápido de gravedad para **Tierra** ($9.81\text{ m/s}^2$), **Luna** ($1.62\text{ m/s}^2$), **Marte** ($3.72\text{ m/s}^2$) y **Júpiter** ($24.79\text{ m/s}^2$).
- **Telemetría en vivo e historial de pruebas:** Panel en tiempo real ($t, x, y, |v|$) y tabla de registro automático para validar experimentos y comparar con herramientas como PhET.
- **Modo Diana:** Reto interactivo para ajustar ángulo y velocidad inicial e impactar en un objetivo situado en el suelo.
- **Escalado uniforme automático:** La proporción entre ejes se adapta dinámicamente para evitar distorsiones visuales en los ángulos de lanzamiento.

---

## 🛠️ Requisitos e Instalación

No necesitas instalar dependencias externas ni configurar frameworks: solo requiere tener **Java JDK 8 o superior** instalado.

### 1. Clonar el repositorio
```bash
git clone https://github.com/TU-USUARIO/Aero-Sim_2D.git
cd Aero-Sim_2D