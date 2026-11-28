#include "Actuator.hpp"
#include <Arduino.h>

void Actuator::begin() {
  pinMode(FAN_IN1_PIN, OUTPUT);
  pinMode(FAN_IN2_PIN, OUTPUT);
  pinMode(FAN_ENA_PIN, OUTPUT);
  pinMode(LIGHT_PIN, OUTPUT);

  digitalWrite(FAN_IN1_PIN, LOW);
  digitalWrite(FAN_IN2_PIN, LOW);
  analogWrite(FAN_ENA_PIN, 0);
  digitalWrite(LIGHT_PIN, LOW);

  doorServo.setPeriodHertz(50);
  doorServo.attach(DOOR_PIN, 500, 2400);
  doorAngle = doorClosedAngle;
  doorServo.write(doorAngle);
}

void Actuator::fanTurn(bool on, int speedLevel) {
  int clampedLevel = constrain(speedLevel, 0, 5);
  if (on && clampedLevel > 0) {
    digitalWrite(FAN_IN1_PIN, HIGH);
    digitalWrite(FAN_IN2_PIN, LOW);
    int pwmDuty = map(clampedLevel, 0, 5, 0, 255);
    analogWrite(FAN_ENA_PIN, pwmDuty);
  } else {
    digitalWrite(FAN_IN1_PIN, LOW);
    digitalWrite(FAN_IN2_PIN, LOW);
    analogWrite(FAN_ENA_PIN, 0);
  }
}

void Actuator::turnLight(bool on) {
  digitalWrite(LIGHT_PIN, on ? HIGH : LOW);
}

void Actuator::openDoor(bool open) {
  int targetAngle = open ? doorOpenAngle : doorClosedAngle;
  if (doorAngle != targetAngle) {
    doorAngle = targetAngle;
    doorServo.write(doorAngle);
  }
}

void Actuator::servoWrite(int angles) {
  int targetAngle = constrain(angles, 0, 180);
  if (this->angles != targetAngle)
    this->angles = targetAngle;
  if (doorAngle != targetAngle) {
    doorAngle = targetAngle;
    doorServo.write(doorAngle);
  }
}
