# PureAcoustic

The idea behind these projects—**PureGNSS**, **PureRF**, and **PureAcoustic**—comes from two things:

1. My love for computing hardware, networking infrastructure, and sensors, along with a need for digital independence—i.e., to be smart and capable enough to operate and understand the ins and outs of computer systems without relying on the internet or AI.
2. A desire to learn more about programming and signal processing, and to demonstrate how far we can push the boundaries of what people think their pocket computers are capable of.

To be clear, upwards of 90% of the programming for these applications was done by Gemini and Antigravity in Android Studio. I merely built the projects into APKs and made a few bug fixes here and there. I don't claim to know a whole lot about programming in Kotlin/JS, nor do I know much about signal processing (mainly used in PureAcoustic as a Fast Fourier Transform), but I know a good deal about Arduinos and computer hardware—and I am actively trying to learn so that one day I can build cool stuff like this on my own.


------------------------------------------------------------------------------------------------------------------------
**PureAcoustic** is an audio spectrum analyser. It's main plot view can be adjusted according to the frequencies you want to analyse. It displays the primary frequency and decibel intensity as a separate data readouts. Currently, it supports audio frequencies of 20Hz - 24kHz. Tested to be accurate upto 22kHz. It is a useful tool for analysing environmental noise, machines etc. where in utilising the highly sensitive microphones of higher end phones, we can visualise audio signals that we may not even be able to hear.

It also has support to change the input mic between different onboard microphones as well as support for external microphones. Additionally it has a waterfall spectrogram and a hold option.

(the first screenshot shows a test at 22kHz)
---
<img width="300" height="600" alt="Screenshot_20261225_212458_PureAcoustic" src="https://github.com/user-attachments/assets/df0b0a3a-3101-4d0e-a8ab-4bd0057e3154" />

<img width="300" height="600" alt="Screenshot_20261225_212307_PureAcoustic" src="https://github.com/user-attachments/assets/81e1073e-51ab-41ab-b694-f708bc516b69" />

<img width="300" height="600" alt="Screenshot_20261225_212311_PureAcoustic" src="https://github.com/user-attachments/assets/f5fc456e-7a69-413c-afbd-4a33c6284120" />



---
## Tech Stack & Structure

Language & UI: Kotlin, Jetpack Compose, Material 3

Build System: Gradle Kotlin DSL (build.gradle.kts, settings.gradle.kts, libs.versions.toml)

Architecture:

data/ — models, sensor telemetry, altitude fusion logic, and track storage
service/ — background tracking service

ui/ — theme and individual readout panes

Android Hardware APIs: Onboard microphones/external wired/wireless microphones(no external servers or internet required for live telemetry)
## Install or Build

### Option 1: Download the APK (Easiest)
1. Go to the **Releases** section on the right side of this GitHub page.
2. Download the latest `.apk` file onto your Android phone.
3. Open the file to install it (you may need to allow **Install from unknown sources** for your browser or file manager).

### Option 2: Build It Yourself
1. Clone or download this repository:
   ```bash
   git clone [https://github.com/Sharan-CRC/PureAcoustic.git](https://github.com/Sharan-CRC/PureAcoustic.git)



