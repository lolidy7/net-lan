package app.ui;

import app.discovery.DiscoveryManager;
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

    @Override
    public void start(Stage primaryStage) {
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
    table.getColumns().addAll(nameCol, ipCol, macCol, servicesCol);

        Button refreshBtn = new Button("Refresh");
        refreshBtn.setOnAction(e -> triggerScan());

        HBox toolbar = new HBox(10, refreshBtn);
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
        statusLabel.setText("Scanning...");
        deviceList.clear();
        new Thread(() -> {
            discoveryManager.getRegistry().clear();
            discoveryManager.start();
            try { Thread.sleep(3000); } catch (InterruptedException ignored) {}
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
