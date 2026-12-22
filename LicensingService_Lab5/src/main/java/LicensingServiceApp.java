import exception.DataAccessException;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.stage.Stage;
import licenseserver.LicenseServer;
import repository.SubscriptionRepository;
import service.EmailNotification;
import service.SmsNotification;
import ui.MainController;

public class LicensingServiceApp extends Application {
    private LicenseServer server;
    private DataAccessException startupError;

    @Override
    public void init() {
        try {
            server = new LicenseServer(new EmailNotification(), new SmsNotification(), SubscriptionRepository.openDefault());
        } catch (DataAccessException e) {
            startupError = e;
        }
    }

    @Override
    public void start(Stage stage) throws Exception {
        if (startupError != null) {
            Alert alert = new Alert(Alert.AlertType.ERROR, startupError.getMessage());
            alert.setHeaderText("Не удалось открыть базу лицензий");
            alert.showAndWait();
            javafx.application.Platform.exit();
            return;
        }
        FXMLLoader loader = new FXMLLoader(getClass().getResource("/view/main_view.fxml"));
        Parent root = loader.load();
        stage.setScene(new Scene(root));
        stage.setTitle("LicensingService — Управление лицензиями");
        stage.setMinWidth(840);
        stage.setMinHeight(620);
        stage.show();
        loader.<MainController>getController().setLicenseServer(server);
    }

    @Override
    public void stop() {
        if (server != null) server.close();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
