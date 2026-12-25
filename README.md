# PureGNSS

The idea behind these projects—**PureGNSS**, **PureRF**, and **PureAcoustic**—comes from two things:

1. My love for computing hardware, networking infrastructure, and sensors, along with a need for digital independence—i.e., to be smart and capable enough to operate and understand the ins and outs of computer systems without relying on the internet or AI.
2. A desire to learn more about programming and signal processing, and to demonstrate how far we can push the boundaries of what people think their pocket computers are capable of.

To be clear, upwards of 90% of the programming for these applications was done by Gemini and Antigravity in Android Studio. I merely built the projects into APKs and made a few bug fixes here and there. I don't claim to know a whole lot about programming in Kotlin/JS, nor do I know much about signal processing (mainly used in PureAcoustic as a Fast Fourier Transform), but I know a good deal about Arduinos and computer hardware—and I am actively trying to learn so that one day I can build cool stuff like this on my own.

**PureGNSS** is an Android tool for GNSS monitoring. It includes several data readouts: an automatic GNSS/barometric altimeter, tracked satellites displayed in a skyplot along with the country of each satellite, a velocity readout, and a covered track display.



<img width="300" height="600" alt="Screenshot_20261225_205144_PureGNSS" src="https://github.com/user-attachments/assets/9e4c1263-1439-42b5-98df-501562577a1b" />
<img width="300" height="600" alt="Screenshot_20261225_205218_PureGNSS" src="https://github.com/user-attachments/assets/c2da5b47-e37d-4ad5-a452-83398463f6d8" />
<img width="300" height="600" alt="Screenshot_20261225_205227_PureGNSS" src="https://github.com/user-attachments/assets/a78bc78e-a8c6-488c-9aaf-70010fadf561" />



---
## Tech Stack & Structure

Language & UI: Kotlin, Jetpack Compose, Material 3

Build System: Gradle Kotlin DSL (build.gradle.kts, settings.gradle.kts, libs.versions.toml)

Architecture:

data/ — models, sensor telemetry, altitude fusion logic, and track storage

service/ — background tracking service

ui/ — theme and individual readout panes

Android Hardware APIs: Onboard GNSS/location receiver and barometric pressure sensor (no external servers or internet required for live telemetry)

## Install or Build

### Option 1: Download the APK (Easiest)
1. Go to the **Releases** section on the right side of this GitHub page.
2. Download the latest `.apk` file onto your Android phone.
3. Open the file to install it (you may need to allow **Install from unknown sources** for your browser or file manager).

### Option 2: Build It Yourself
1. Clone or download this repository:
   ```bash
   git clone [https://github.com/Sharan-CRC/PureGNSS.git](https://github.com/Sharan-CRC/PureGNSS.git)
