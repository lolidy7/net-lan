package app.ui;

import app.discovery.DiscoveryManager;
import app.util.NetUtil;
import app.model.Device;
import app.model.Service;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.List;
import java.util.stream.Collectors;

public class MainApp extends Application {
    private final ObservableList<Device> deviceList = FXCollections.observableArrayList();
    private final DiscoveryManager discoveryManager = new DiscoveryManager();
    private final Label statusLabel = new Label("Idle");
    private final ObservableList<NetUtil.InterfaceInfo> interfaces = FXCollections.observableArrayList();
    private final ComboBox<NetUtil.InterfaceInfo> interfaceCombo = new ComboBox<>(interfaces);

    @Override
    public void start(Stage primaryStage) {
        interfaces.setAll(NetUtil.getUsableInterfaces());
        if (!interfaces.isEmpty()) {
            interfaceCombo.getSelectionModel().select(0);
        }
        TableView<Device> table = new TableView<>(deviceList);
    TableColumn<Device, String> nameCol = new TableColumn<>("Name");
    nameCol.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(data.getValue().getName()));
    TableColumn<Device, String> ipCol = new TableColumn<>("IP");
    ipCol.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(
        data.getValue().getIpAddresses().isEmpty() ? "" : data.getValue().getIpAddresses().get(0).getHostAddress()
    ));
    TableColumn<Device, String> macCol = new TableColumn<>("MAC");
    macCol.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(data.getValue().getMacAddress()));
    TableColumn<Device, String> servicesCol = new TableColumn<>("Services");
    servicesCol.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(
        data.getValue().getServices().stream().map(Service::getType).collect(Collectors.joining(", "))
    ));
    nameCol.setSortable(false);
    ipCol.setSortable(false);
    macCol.setSortable(false);
    servicesCol.setSortable(false);
    table.getColumns().addAll(nameCol, ipCol, macCol, servicesCol);

        Button refreshBtn = new Button("Refresh");
        refreshBtn.setOnAction(e -> triggerScan());

        interfaceCombo.setPromptText("Select network...");
        interfaceCombo.setMinWidth(250);
        interfaceCombo.valueProperty().addListener((obs, oldV, newV) -> {
            if (newV != null) triggerScan();
        });

        HBox toolbar = new HBox(10, new Label("Interface:"), interfaceCombo, refreshBtn);
        toolbar.setPadding(new Insets(10));

        BorderPane root = new BorderPane();
        root.setTop(toolbar);
        root.setCenter(table);
        root.setBottom(statusLabel);
        BorderPane.setMargin(statusLabel, new Insets(5));

        Scene scene = new Scene(root, 700, 400);
        primaryStage.setTitle("LAN Device Scanner");
        primaryStage.setScene(scene);
        primaryStage.show();

        triggerScan();
    }

    private void triggerScan() {
        NetUtil.InterfaceInfo selected = interfaceCombo.getSelectionModel().getSelectedItem();
        if (selected == null) {
            statusLabel.setText("No network selected");
            return;
        }
    System.out.println("[DEBUG] Network interface chosen: " + selected.displayName + " (" + selected.subnet + ")"); System.out.flush();
        statusLabel.setText("Scanning on " + selected.subnet + "...");
        deviceList.clear();
        new Thread(() -> {
            discoveryManager.getRegistry().clear();
            // Pass selected interface's address to MdnsWorker
            discoveryManager.setMdnsWorker(new app.discovery.MdnsWorker(selected.address));
            // Parse subnet and prefix
            String[] subnetParts = selected.subnet.split("/");
            String subnet = subnetParts[0];
            int prefix = Integer.parseInt(subnetParts[1]);
            discoveryManager.start(subnet, prefix);
            try { Thread.sleep(5000); } catch (InterruptedException ignored) {}
            discoveryManager.stop();
            List<Device> found = List.copyOf(discoveryManager.getRegistry().getDevices());
            Platform.runLater(() -> {
                deviceList.setAll(found);
                statusLabel.setText("Scan complete: " + found.size() + " device(s)");
            });
        }).start();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
