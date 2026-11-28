package in.hamshik.Controller.CardCtrl;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.function.Consumer;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

import in.hamshik.Helpers.CloudRequest;
import in.hamshik.Helpers.FXMLPipeline;
import in.hamshik.Helpers.VarHelpers;
import in.hamshik.Controller.MainCtrl.DeviceMngCtrl;
import in.hamshik.Helpers.CardManager.DeviceInfo;
import in.hamshik.WifiHandler.WifiSender;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.event.ActionEvent;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.VBox;

public class CardShowerCtrl {

    @FXML private VBox cardRoot;
    @FXML private Label varNameLabel, 
        sensorNameLabel, 
        readingLabel, valueLabel, permissionLabel;
    @FXML private Slider valueSlider;
    @FXML private Button editBtn, deleteBtn;
    @FXML private ToggleButton toggleBtn;

    private DeviceInfo info;
    private boolean sliderWritable;
    private boolean sliderTrackUpdatePending;
    private Consumer<CardShowerCtrl> onDelete;
    private Consumer<CardShowerCtrl> onEdit;

    // Observable properties for reactive UI updates
    private final DoubleProperty numericValue = new SimpleDoubleProperty(0.0);
    private final StringProperty displayValue = new SimpleStringProperty("--");

    @FXML
    protected void initialize() {
        // 1. Unidirectional binding: UI label updates automatically with displayValue
        valueLabel.textProperty().bind(displayValue);

        // Keep the slider in sync with readings received from the device.
        numericValue.addListener((obs, oldVal, newVal) -> {
            if (info == null) return;
            valueSlider.setValue(newVal.doubleValue());
        });
        valueSlider.valueProperty().addListener((obs, oldVal, newVal) -> {
            if (info == null) return;
            double value = newVal.doubleValue();
            displayValue.set(info.var().type() == VarHelpers.Type.INT
                    ? Long.toString(Math.round(value)) : String.format("%.2f", value));
            requestSliderTrackUpdate();
        });
    }

    public void setup(DeviceInfo info) {
        this.info = info;
        varNameLabel.setText(info.var().name());
        sensorNameLabel.setText(info.sensorName());
        readingLabel.setText("Current value (" + info.var().type().toString() + ")");
        permissionLabel.setText("ACCESS  " + info.var().permission());

        boolean isBool = info.var().type() == VarHelpers.Type.BOOL;
        boolean isNumeric = info.var().type() == VarHelpers.Type.INT || info.var().type() == VarHelpers.Type.FLOAT;
        boolean isString = info.var().type() == VarHelpers.Type.STRING;
        valueLabel.setManaged(isNumeric || isString);
        valueLabel.setVisible(isNumeric || isString);
        valueSlider.setMin(Math.min(info.range().from(), info.range().to()));
        valueSlider.setMax(Math.max(info.range().from(), info.range().to()));
        valueSlider.setBlockIncrement(info.var().type() == VarHelpers.Type.INT ? 1.0 : 0.1);
        valueSlider.setMajorTickUnit(info.var().type() == VarHelpers.Type.INT
                ? 1.0 : Math.max(0.1, (valueSlider.getMax() - valueSlider.getMin()) / 4.0));
        // Keep the thumb continuous while dragging; integer values are rounded on display/write.
        valueSlider.setSnapToTicks(false);
        valueSlider.setDisable(info.var().permission() == VarHelpers.Permissions.RO);
        toggleBtn.setDisable(info.var().permission() == VarHelpers.Permissions.RO);
        sliderWritable = info.var().permission() != VarHelpers.Permissions.RO;

        switch (info.var().permission()) {
            case RW -> {
                if (isBool) 
                    FXMLPipeline.setManagedVisibleTo(true, toggleBtn);
                else if (isNumeric)
                    FXMLPipeline.setManagedVisibleTo(true, valueSlider);
            }
            case RO -> {
                if (isBool) {
                    FXMLPipeline.setManagedVisibleTo(true, toggleBtn);
                    toggleBtn.setDisable(true);
                } else if (isNumeric)
                    FXMLPipeline.setManagedVisibleTo(true, valueSlider);
            }
            
            case WO -> {
                if (isBool) 
                    // BOOL + WO: toggle only for writing
                    FXMLPipeline.setManagedVisibleTo(true, toggleBtn);
                else if (isNumeric)
                    FXMLPipeline.setManagedVisibleTo(true, valueSlider);
            }
        }
        updateValue(toDstTy(info.var().type(),
            DeviceMngCtrl.getVal(info.var().type(),
                WifiSender.sendDataToESP32(info.device(),
                    CloudRequest.createGetVarJson(info.var().name()).toString()))
            )
        );
        requestSliderTrackUpdate();
    }

    private void requestSliderTrackUpdate() {
        if (sliderTrackUpdatePending) return;
        sliderTrackUpdatePending = true;
        Platform.runLater(() -> {
            sliderTrackUpdatePending = false;
            updateSliderTrack();
        });
    }

    private void updateSliderTrack() {
        if (valueSlider == null) return;
        var track = valueSlider.lookup(".track");
        if (track == null) return;
        if (!sliderWritable) {
            track.setStyle("");
            return;
        }
        double min = valueSlider.getMin();
        double max = valueSlider.getMax();
        double percent = max > min ? (valueSlider.getValue() - min) / (max - min) * 100.0 : 100.0;
        percent = Math.max(0.0, Math.min(100.0, percent));
        track.setStyle(String.format(
                "-fx-background-color: linear-gradient(to right, #00a9a5 0%%, #00a9a5 %.2f%%, #dce9e9 %.2f%%, #dce9e9 100%%);",
                percent, percent));
    }

    public void updateValue(JsonElement element) {
        if (element == null || element.isJsonNull()) {
            displayValue.set("--");
            numericValue.set(0.0);
            return;
        }

        if (element.isJsonPrimitive()) {
            var prim = element.getAsJsonPrimitive();
            if (prim.isNumber()) {
                double val = prim.getAsDouble();
                numericValue.set(val);
                if (info != null && "FLOAT".equalsIgnoreCase(info.var().type().toString())) {
                    displayValue.set(String.format("%.2f", val));
                } else if (info != null && ("INT".equalsIgnoreCase(info.var().type().toString()) || "UNSIGNED".equalsIgnoreCase(info.var().type().toString()))) {
                    displayValue.set(String.valueOf(prim.getAsLong()));
                } else {
                    displayValue.set(prim.getAsString());
                }
            } else if (prim.isBoolean()) {
                boolean b = prim.getAsBoolean();
                numericValue.set(b ? 1.0 : 0.0);
                displayValue.set(b ? "HIGH" : "LOW");
                // Sync toggle button state without firing the action handler
                if (toggleBtn != null && toggleBtn.isManaged()) {
                    toggleBtn.setSelected(b);
                    toggleBtn.setText(b ? "ON" : "OFF");
                    toggleBtn.getStyleClass().removeAll("bool-toggle-on", "bool-toggle-off");
                    toggleBtn.getStyleClass().add(b ? "bool-toggle-on" : "bool-toggle-off");
                }
            } else {
                String str = prim.getAsString();
                displayValue.set(str);
                try {
                    numericValue.set(Double.parseDouble(str));
                } catch (NumberFormatException _) {}
            }
        }
    }

    @FXML
    private void handleToggle(ActionEvent event) {
        if (info == null) return;
        boolean newState = toggleBtn.isSelected();
        toggleBtn.setText(newState ? "ON" : "OFF");
        toggleBtn.getStyleClass().removeAll("bool-toggle-on", "bool-toggle-off");
        toggleBtn.getStyleClass().add(newState ? "bool-toggle-on" : "bool-toggle-off");
        displayValue.set(newState ? "HIGH" : "LOW");
        numericValue.set(newState ? 1.0 : 0.0);
        WifiSender.sendDataToESP32(info.device(),
            CloudRequest.createSetVarJson(info.var().name(), new JsonPrimitive(newState)).toString());
    }

    @FXML
    private void handleEdit(ActionEvent event) {
        if (onEdit != null) 
            onEdit.accept(this);

    }

    @FXML
    private void handleDelete(ActionEvent event) {
        if (onDelete != null) 
            onDelete.accept(this); 
    }

    public void setOnDelete(Consumer<CardShowerCtrl> onDelete) {
        this.onDelete = onDelete;
    }

    public void setOnEdit(Consumer<CardShowerCtrl> onEdit) {
        this.onEdit = onEdit;
    }

    public VBox getCardRoot() {
        return cardRoot;
    }

    public DeviceInfo getInfo() {
        return info;
    }

    public DoubleProperty numericValueProperty() {
        return numericValue;
    }

    public StringProperty displayValueProperty() {
        return displayValue;
    }

    @FXML private void handleSliderCommit() {
        if (info == null || info.var().permission() == VarHelpers.Permissions.RO) return;
        double value = valueSlider.getValue();
        JsonPrimitive jsonValue = info.var().type() == VarHelpers.Type.INT
                ? new JsonPrimitive(Math.round(value)) : new JsonPrimitive(value);
        WifiSender.sendDataToESP32(info.device(),
                CloudRequest.createSetVarJson(info.var().name(), jsonValue).toString());
    }

    public JsonPrimitive toDstTy(VarHelpers.Type type, String val){
        switch (type) {
            case BOOL -> {
                if(val.equalsIgnoreCase("on") || val.equals("1") || val.equalsIgnoreCase("true")){
                    return new JsonPrimitive(true);
                }
                else if(val.equalsIgnoreCase("off") || val.equals("0") || val.equalsIgnoreCase("false")){
                    return new JsonPrimitive(false);
                }
                else return null;
            }

            case INT -> {
                try {
                    BigInteger intVal = new BigInteger(val);
                    return new JsonPrimitive(intVal);
                } catch(NumberFormatException _){
                    return null;
                }
            }
            case FLOAT -> {
                try {
                    BigDecimal fVal = new BigDecimal(val);
                    return new JsonPrimitive(fVal);
                } catch(NumberFormatException _){
                    return null;
                }
            }
            case STRING -> new JsonPrimitive(val);
            default -> {}
        }
        return null;
    }

}
