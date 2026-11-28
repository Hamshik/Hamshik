#pragma once

#include <ArduinoJson.h>

#include <VarRegister/templates.hpp>
#include <functional>
#include <string>
#include <utility>

enum Permission { RO = 0, RW, WO };

class CloudVarBase {
 private:
  std::function<void(const CloudVarBase&)> changeCallback;

 protected:
  void notifyChanged() const {
    if (changeCallback) changeCallback(*this);
  }

 public:
  virtual ~CloudVarBase() = default;

  virtual const std::string& getName() const = 0;
  virtual void setValJson(JsonObject& dst, const String& key) const = 0;
  virtual bool fromJson(JsonVariantConst src) = 0;
  virtual Permission permissionMod() const = 0;
  virtual Type type() const = 0;
  virtual double rangeMin() const = 0;
  virtual double rangeMax() const = 0;
  void setChangeCallback(std::function<void(const CloudVarBase&)> callback) { changeCallback = std::move(callback); }
};

void registerCloudVar(const std::string& name, CloudVarBase* variable);

_T class CloudVar : public CloudVarBase {
 private:
  Value<T> value;
  const std::string name;
  Permission permission;
  double minimum;
  double maximum;

 public:
  CloudVar(const std::string& variableName, const T& initialValue, Permission permission, double minValue = 0,
           double maxValue = 1)
      : value(initialValue),
        name(variableName),
        permission(permission),
        minimum(minValue),
        maximum(maxValue)
  {
    if (!name.empty()) registerCloudVar(name, this);
  }

  T get() const { return value.get(); }

  CloudVar& set(T newValue) {
    value = std::move(newValue);
    notifyChanged();
    return *this;
  }

  // Let arithmetic CloudVars participate in normal expressions, e.g.
  // `int next = temperature + 1` and `temperature += 1`.
  _V operator V() const { return value; }

  CloudVar& operator=(const T& newValue) { return set(newValue); }

  _V CloudVar& operator+=(const V& amount) { return set(value + amount); }

  _V CloudVar& operator-=(const V& amount) { return set(value - amount); }

  _V CloudVar& operator*=(const V& amount) { return set(value * amount); }

  _V CloudVar& operator/=(const V& amount) { return set(value / amount); }

  _V CloudVar& operator%=(const V& amount) { return set(value % amount); }

  _V CloudVar& operator++() { return set(++value); }

  _V T operator++(int) {
    T previous = value.get();
    ++value;
    notifyChanged();
    return previous;
  }

  _V CloudVar& operator--() {
    --value;
    notifyChanged();
    return *this;
  }

  _V T operator--(int) {
    T previous = value.get();
    --value;
    notifyChanged();
    return previous;
  }

  _V bool operator==(const V b) const { return this->value == b; }
  _V bool operator!=(const V b) const { return this->value != b; }
  _V bool operator>(const V b) const { return this->value > b; }
  _V bool operator<(const V b) const { return this->value < b; }
  _V bool operator>=(const V b) const { return this->value >= b; }
  _V bool operator<=(const V b) const { return this->value <= b; }

  const std::string& getName() const override { return name; }

  void setValJson(JsonObject& dst, const String& key) const override { dst[key].set(value.get()); }

  bool fromJson(JsonVariantConst src) override {
    if (!src.is<T>()) return false;

    set(src.as<T>());
    return true;
  }

  Type type() const override { return value.types(); };

  Permission permissionMod() const override { return permission; }
  double rangeMin() const override { return minimum; }
  double rangeMax() const override { return maximum; }
};
