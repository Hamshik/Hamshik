
#include "CloudVar.hpp"
#include "DHT.h"
#include "Sensor.hpp"

void Sensor::readSensors() {
  float temperatureC = dht.readTemperature();
  if (isnan(temperatureC))
    Serial.println("Failed to read temperature from DHT11 sensor.");
  else {
    int roundedTemp = static_cast<int>(std::lround(temperatureC));
    if (temp.get() != roundedTemp) temp = roundedTemp;
  }

  // 3-pin LDR module (GND, VCC, DO) outputs digital HIGH/LOW (typically LOW = bright, HIGH = dark).
  bool isBright = digitalRead(LDR_PIN) == LOW;
  if (lightSen.get() != isBright) lightSen = isBright;

}