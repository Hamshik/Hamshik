package in.hamshik.Controller.MainCtrl;

import java.util.ArrayList;
import java.util.List;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import in.hamshik.App;
import in.hamshik.Controller.CardCtrl.WifiCardCtrl;
import in.hamshik.DNSHandler.Esp32WebSocketClient;
import in.hamshik.DNSHandler.Esp32WebSocketClient.DeviceListener;
import in.hamshik.DNSHandler.WiFiScanner.EspDevice;
import in.hamshik.WifiHandler.WifiDisplayer;
import in.hamshik.Helpers.FXMLPipeline;
import in.hamshik.Helpers.VarHelpers.*;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.SplitPane;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

public class DeviceMngCtrl extends Controller {
    @FXML
    private ProgressIndicator loadingSpinner;
    @FXML
    private Label statusLabel;
    @FXML
    public SplitPane root;
    @FXML
    private VBox deviceListContainer;
    @FXML
    private StackPane modalOverlay;
    @FXML
    private WifiCardCtrl cardRootController;
    public EspDevice activeDevice;

    private WifiDisplayer wifiDisplayer;

    @FXML
    protected void initialize() {
        super.initialize(); // Uses this screen's own fields (wifiBut, root, etc.)
        wifiBut.setOnAction(e -> wifiShow());
        cardRootController.setOnConnect(device -> {
            statusLabel.setText("Connecting to " + device.host() + "...");
            wifiDisplayer.connectManually(device);
        });
        cardRootController.setOnDismiss(this::closeManualConnection);
        wifiDisplayer = new WifiDisplayer(
                loadingSpinner,
                statusLabel,
                deviceListContainer,
                device -> {
                    System.out.println("Selected ESP32: " + device.name() + " (" + device.host() + ")");
                    if (wifiBut != null)
                        wifiBut.setText(device.name());
                    Esp32WebSocketClient.connect(device, getDeviceListener());
                    activeDevice = device;
                },
                () -> {
                    System.out.println("ESP32 Disconnected");
                    App.fxmlPipeline.setWifiButtonConnected(false);
                    if (wifiBut != null)
                        wifiBut.setText("Disconnected");
                    FXMLPipeline.dashCtrl.createSetVarJsoniableNames(List.of());
                    Esp32WebSocketClient.disconnect();
                });
    }

    public void dispose() {
        wifiDisplayer.dispose();
        Esp32WebSocketClient.disconnect();
    }

    /** Disconnects the dashboard after OTA succeeds because the ESP32 is rebooting. */
    public void disconnectForFirmwareRestart() {
        Esp32WebSocketClient.disconnect();
        if (wifiDisplayer != null) wifiDisplayer.disconnect();
        activeDevice = null;
        statusLabel.setText("Disconnected. ESP32 is restarting after the firmware update.");
    }

    @FXML
    public void wifiShow() {
        wifiDisplayer.show();
    }

    @FXML
    private void showManualConnection() {
        wifiDisplayer.hide();
        statusLabel.setText("Enter the ESP32 IP address to connect manually.");
        modalOverlay.setManaged(true);
        modalOverlay.setVisible(true);
    }

    private void closeManualConnection() {
        modalOverlay.setVisible(false);
        modalOverlay.setManaged(false);
    }

    @FXML
    private void closeCard(MouseEvent event) {
        if (event.getTarget() == modalOverlay)
            closeManualConnection();
    }

    DeviceListener getDeviceListener() {
        return new Esp32WebSocketClient.DeviceListener() {
            @Override
            public void onConnectingState() {
                wifiBut.setText("Connecting");
                loadingSpinner.setVisible(true);
                statusLabel.setText("Connecting to " + wifiDisplayer.getConnectingDeviceName() + "...");
                FXMLPipeline.dashCtrl.createSetVarJsoniableNames(List.of());
            }

            @Override
            public void onConnected() {
                wifiDisplayer.markConnected();
                App.fxmlPipeline.setWifiButtonConnected(true);
                App.fxmlPipeline.setWifiButText(wifiDisplayer.getConnectedDeviceName());
                loadingSpinner.setVisible(false);
                statusLabel.setText("Connected to " + wifiDisplayer.getConnectedDeviceName());
            }

            @Override
            public void onVariablesReceived(JsonObject response) {
                List<Variable> names = readVariableNames(response);
                FXMLPipeline.dashCtrl.createSetVarJsoniableNames(names);
                System.out.println("Loaded " + names.size() + " ESP32 variable names.");
                updateInitialVariableValues(response);
            }

            @Override
            public void onVariableUpdated(String varName, JsonElement value) {
                if (FXMLPipeline.dashCtrl != null)
                    FXMLPipeline.dashCtrl.updateVariable(varName, value);
                if(FXMLPipeline.eval != null)
                    FXMLPipeline.eval.updateVariable(varName, value);
            }

            @Override
            public void onFailedConnection() {
                loadingSpinner.setVisible(false);
                wifiDisplayer.connectionFailed();
                App.fxmlPipeline.setWifiButtonConnected(false);
                App.fxmlPipeline.setWifiButText("Disconnected");
                statusLabel
                        .setText("Couldn't connect to the ESP32. Check the address, port, and device, then try again.");
                FXMLPipeline.dashCtrl.createSetVarJsoniableNames(List.of());
            }

            @Override
            public void onDisconnectedCallback() {
                loadingSpinner.setVisible(false);
                wifiDisplayer.disconnect();
                App.fxmlPipeline.setWifiButtonConnected(false);
                App.fxmlPipeline.setWifiButText("Disconnected");
                statusLabel.setText("ESP32 connection lost.");
                FXMLPipeline.dashCtrl.createSetVarJsoniableNames(List.of());
            }
        };
    }

    private List<Variable> readVariableNames(JsonObject response) {
        if (response == null)
            return List.of();

        JsonObject variables = null;
        for (var entry : response.entrySet()) {
            String key = entry.getKey();
            if (key.equalsIgnoreCase("Variables")
                    && entry.getValue().isJsonObject()) {
                variables = entry.getValue().getAsJsonObject();
                break;
            }
        }

        if (variables == null)
            return List.of();

        List<Variable> names = new ArrayList<>();
        for (var variable : variables.entrySet()) {
            if (!variable.getValue().isJsonObject())
                continue;

            var valObj = variable.getValue().getAsJsonObject();
            var typeEl = valObj.get("datatypes");
            var permEl = valObj.get("Permissions");

            if (typeEl == null || permEl == null)
                continue;

            int typeIdx = typeEl.getAsInt();
            int permIdx = permEl.getAsInt();

            if (typeIdx < 0 || typeIdx >= Type.values().length)
                continue;
            if (permIdx < 0 || permIdx >= Permissions.values().length)
                continue;

            var ty = Type.values()[typeIdx];
            Double rangeMin = null;
            Double rangeMax = null;
            var rangeEl = valObj.get("range");
            if (rangeEl != null && rangeEl.isJsonObject()) {
                var range = rangeEl.getAsJsonObject();
                if (range.has("min") && range.has("max")
                        && range.get("min").isJsonPrimitive() && range.get("max").isJsonPrimitive()
                        && range.get("min").getAsJsonPrimitive().isNumber()
                        && range.get("max").getAsJsonPrimitive().isNumber()) {
                    rangeMin = range.get("min").getAsDouble();
                    rangeMax = range.get("max").getAsDouble();
                }
            }
            names.add(new Variable(variable.getKey(),
                    ty,
                    Permissions.values()[permIdx], rangeMin, rangeMax));
        }

        return names;
    }

    private void updateInitialVariableValues(JsonObject response) {
        if (response == null || FXMLPipeline.dashCtrl == null)
            return;

        JsonObject variables = null;
        for (var entry : response.entrySet()) {
            if (entry.getKey().equalsIgnoreCase("Variables")
                    && entry.getValue().isJsonObject()) {
                variables = entry.getValue().getAsJsonObject();
                break;
            }
        }

        if (variables == null)
            return;

        for (var entry : variables.entrySet()) {
            FXMLPipeline.dashCtrl.updateVariable(entry.getKey(), getValue(entry.getValue()));
        }
    }

    public static String getVal(Type ty, JsonElement val) {
        val = getValue(val);
        if (val == null || val.isJsonNull() || !val.isJsonPrimitive())
            return null;

        switch (ty) {
            case BOOL:
                var primitive = val.getAsJsonPrimitive();
                if (!primitive.isBoolean())
                    return null;
                return primitive.getAsBoolean() ? "true" : "false";
            case FLOAT:
                return val.getAsBigDecimal().toString();
            case INT:
                return val.getAsBigInteger().toString();
            case STRING:
                return new JsonPrimitive(val.getAsString()).toString();
            default: return null;
        }
    }

    public static JsonElement getValue(JsonElement val) {
        if (val == null)
            return null;
        if (val.isJsonObject()) {
            JsonObject object = val.getAsJsonObject();
            if (object.has("Value"))
                return object.get("Value");
        }
        return val;
    }
}
