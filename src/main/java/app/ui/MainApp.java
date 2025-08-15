package app.ui;

import app.discovery.DiscoveryManager;
import app.discovery.NameResolver;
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
    private final java.util.Map<String, NameResolver.NameResult> nameResults = new java.util.concurrent.ConcurrentHashMap<>();

    @Override
    public void start(Stage primaryStage) {
        interfaces.setAll(NetUtil.getUsableInterfaces());
        if (!interfaces.isEmpty()) {
            interfaceCombo.getSelectionModel().select(0);
        }
        TableView<Device> table = new TableView<>(deviceList);
    TableColumn<Device, String> nameCol = new TableColumn<>("Name");
    nameCol.setCellValueFactory(data -> {
        String name = data.getValue().getName();
        if (name == null || name.isEmpty()) {
            return new javafx.beans.property.SimpleStringProperty("Unknown");
        }
        return new javafx.beans.property.SimpleStringProperty(name);
    });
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

        // Details pane
        VBox detailsPane = new VBox(5);
        detailsPane.setPadding(new Insets(10));
        Label detailsLabel = new Label("Select a device for details");
        detailsPane.getChildren().add(detailsLabel);
        table.getSelectionModel().selectedItemProperty().addListener((obs, oldV, dev) -> {
            if (dev == null) {
                detailsLabel.setText("Select a device for details");
            } else {
                String ip = dev.getIpAddresses().isEmpty() ? "?" : dev.getIpAddresses().get(0).getHostAddress();
                NameResolver.NameResult nr = nameResults.get(ip);
                StringBuilder sb = new StringBuilder();
                sb.append("Best name: ").append(dev.getName() == null ? "" : dev.getName()).append("\n");
                if (nr != null) {
                    sb.append("Source: ").append(nr.source).append("\n");
                    sb.append("Confidence: ").append(nr.confidence).append("\n");
                }
                // All candidates (for now, just best)
                sb.append("All candidates:\n");
                if (nr != null) {
                    sb.append("- ").append(nr.name).append(" (method: ").append(nr.source).append(", confidence: ").append(nr.confidence).append(")\n");
                }
                detailsLabel.setText(sb.toString());
            }
        });

        BorderPane root = new BorderPane();
        root.setTop(toolbar);
        root.setCenter(table);
        root.setBottom(statusLabel);
        root.setRight(detailsPane);
        BorderPane.setMargin(statusLabel, new Insets(5));

        Scene scene = new Scene(root, 900, 400);
        primaryStage.setTitle("LAN Device Scanner");
        primaryStage.setScene(scene);
        primaryStage.show();

        // Subscribe to name updates
        discoveryManager.getRegistry().setDiscoveryManager(discoveryManager);
        if (discoveryManager != null) {
            try {
                java.lang.reflect.Field f = discoveryManager.getClass().getDeclaredField("nameResolver");
                f.setAccessible(true);
                NameResolver nr = (NameResolver)f.get(discoveryManager);
                if (nr != null) {
                    nr.setOnNameUpdated((ip, result) -> Platform.runLater(() -> {
                        nameResults.put(ip.getHostAddress(), result);
                        for (Device d : deviceList) {
                            if (!d.getIpAddresses().isEmpty() && d.getIpAddresses().get(0).equals(ip)) {
                                d.setName(result.name);
                                // Highlight row (fade)
                                int idx = deviceList.indexOf(d);
                                table.getSelectionModel().clearSelection();
                                table.getSelectionModel().select(idx);
                                // Could add a fade animation here if desired
                            }
                        }
                    }));
                }
            } catch (Exception ignored) {}
        }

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
