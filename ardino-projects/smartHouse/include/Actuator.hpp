#pragma once

#include "CloudVar.hpp"
#include <ESP32Servo.h>

#define FAN_IN1_PIN 19
#define FAN_IN2_PIN 23
#define FAN_ENA_PIN 26
#define LIGHT_PIN 21
#define DOOR_PIN 22

class Actuator {
  Servo doorServo;
  int doorOpenAngle = 90;
  int doorClosedAngle = 0;
  int doorAngle = doorClosedAngle;

public:
  const CloudVar<bool>& fan = *new CloudVar<bool>("fan", false, Permission::RW);
  const CloudVar<int>& fanSpeed = *new CloudVar<int>("fan speed", 2, Permission::RW, 0, 5);
  const CloudVar<bool>& light = *new CloudVar<bool>("bulb", false, Permission::RW);
  const CloudVar<bool>& door = *new CloudVar<bool>("door", false, Permission::RW);
  CloudVar<int>& angles = *new CloudVar<int>("servo angles", 0, Permission::RW, 0, 85);

  void begin();
  void fanTurn(bool on, int speedLevel = 2);
  void servoWrite(int angles);
  void turnLight(bool on);
  void openDoor(bool open);
};