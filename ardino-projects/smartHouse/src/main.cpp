#include <CloudVar.hpp>
#include <DHT.h>
#include <JavaIoTKit.hpp>
#include <cmath>
#include "Actuator.hpp"
#include "Sensor.hpp"

JavaIoTKit ioTKit("Harshitha Iphone", "Harshitha2020", "Hamshik");

Sensor sensor{};
Actuator actuator{};

unsigned long lastSensorReadMs = 0;


void setup() {
  Serial.begin(115200);
  sensor.begin();
  actuator.begin();

  ioTKit.begin();
  Serial.println("Async Web & WebSocket server started on port 80.");
}

void loop() {
  ioTKit.loop();
  sensor.readSensors();
  actuator.fanTurn(actuator.fan, actuator.fanSpeed);
  actuator.turnLight(actuator.light);
  // actuator.openDoor(actuator.door);
  actuator.servoWrite(actuator.angles);
}