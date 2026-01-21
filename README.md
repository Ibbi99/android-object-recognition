# Object Recognition Using Smartphone

Android application for real-time object recognition using the smartphone camera and on-device machine learning.

## Overview
This project demonstrates a mobile computer vision system capable of detecting and classifying objects in real time without relying on cloud services or internet connectivity. The application runs entirely on-device, highlighting the feasibility of Edge AI on modern smartphones.

## Features
- Real-time object detection using the device camera  
- On-device inference (offline operation)
- Bounding boxes with class labels and confidence scores
- Frame capture and local image saving
- Low-latency processing optimized for mobile devices

## Technology Stack
- Android Studio
- Android (CameraX / Camera2)
- Kotlin
- TensorFlow Lite
- Optimized CNN models (e.g. MobileNet / lightweight YOLO)

## System Architecture
1. Live camera frames are captured from the smartphone camera  
2. Frames are preprocessed (resize, normalization)
3. An optimized deep learning model performs object detection
4. Detection results (labels, bounding boxes, confidence) are overlaid on the camera preview in real time

All processing is performed locally on the device.

## Requirements
- Android device with camera support
- Android Studio (for development and build)
- Minimum Android version compatible with CameraX and TensorFlow Lite

## How to Run
1. Clone the repository
2. Open the project in Android Studio
3. Sync Gradle
4. Run the app on a physical Android device (recommended)

## Results
Testing on real-world objects confirmed correct real-time detection with low latency, validating the practicality of deploying deep learning–based object recognition directly on smartphones.

## Use Cases
- Visual assistance
- Educational applications
- Automated inventory systems
- Mobile computer vision research

## Author
Ibbi99  

