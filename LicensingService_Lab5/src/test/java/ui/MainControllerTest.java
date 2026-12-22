package ui;

import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.stage.Stage;
import javafx.stage.Window;
import licenseserver.LicenseServer;
import model.SoftwareLicense;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import repository.SubscriptionRepository;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfSystemProperty(named = "javafx.test", matches = "true")
class MainControllerTest {
    @BeforeAll
    static void startJavaFx() throws InterruptedException {
        var ready = new CountDownLatch(1);
        Platform.startup(() -> {
            Platform.setImplicitExit(false);
            ready.countDown();
        });
        assertTrue(ready.await(20, TimeUnit.SECONDS));
    }

    @AfterAll
    static void stopJavaFx() {
        Platform.exit();
    }

    @Test
    void registersAndPaysThroughTheFormAndExplainsErrors() throws Exception {
        var task = new FutureTask<Void>(() -> {
            var repository = new SubscriptionRepository("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", "");
            repository.initDatabase();
            var server = new LicenseServer((text, recipient) -> {}, (text, recipient) -> {}, repository);
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/view/main_view.fxml"));
            Parent root = loader.load();
            Stage stage = new Stage();
            stage.setScene(new Scene(root));
            stage.show();
            try {
                loader.<MainController>getController().setLicenseServer(server);
                Ctrl form = new Ctrl(root);
                assertTrue(form.field("seats").isDisabled());
                form.type("email", "qa@example.test");
                form.type("phone", "8 (900) 000-00-01");
                form.type("owner", "Тестовая компания");
                form.combo("type").setValue("CORPORATE");
                form.combo("plan").setValue("PREMIUM");
                assertFalse(form.field("seats").isDisabled());
                form.type("seats", "2");
                form.type("basePrice", "ошибка");
                form.type("balance", "1000");
                ((CheckBox) root.lookup("#cloud")).setSelected(true);
                ((CheckBox) root.lookup("#archive")).setSelected(true);
                assertTrue(form.resultOf("registerButton").contains("Базовая цена"));
                assertTrue(server.getAllSubscriptions().isEmpty());

                form.type("basePrice", "100,00");
                form.button("registerButton").fire();
                TableView<?> table = (TableView<?>) root.lookup("#table");
                assertEquals(1, table.getItems().size());
                assertEquals("", form.field("email").getText());
                assertEquals("USER", form.combo("type").getValue());
                assertEquals(2, server.findByEmail("qa@example.test").getAppliedSyncs().size());
                assertTrue(((Label) root.lookup("#clientCount")).getText().contains("1"));
                assertTrue(((Label) root.lookup("#revenue")).getText().contains("760,00"));
                table.getSelectionModel().select(0);
                assertEquals("qa@example.test", form.field("payEmail").getText());
                assertTrue(form.resultOf("payButton").contains("760,00"));
                assertTrue(((SoftwareLicense) table.getItems().get(0)).isPaid());
                assertEquals(240.0, server.findByEmail("qa@example.test").getBalance());
                assertTrue(form.resultOf("payButton").contains("Недостаточно средств"));
                form.type("payEmail", "missing@example.test");
                assertTrue(form.resultOf("payButton").contains("не найдена"));
            } finally {
                stage.close();
                server.close();
            }
            return null;
        });
        Platform.runLater(task);
        task.get(35, TimeUnit.SECONDS);
    }

    private record Ctrl(Parent root) {
        TextField field(String id) { return (TextField) root.lookup("#" + id); }
        void type(String id, String value) { field(id).setText(value); }
        Button button(String id) { return (Button) root.lookup("#" + id); }

        @SuppressWarnings("unchecked")
        ComboBox<String> combo(String id) { return (ComboBox<String>) root.lookup("#" + id); }

        String resultOf(String buttonId) {
            var message = new AtomicReference<String>();
            Platform.runLater(() -> {
                for (Window window : java.util.List.copyOf(Window.getWindows())) {
                    if (window.getScene().getRoot() instanceof DialogPane dialog) {
                        message.set(dialog.getContentText());
                        ((Button) dialog.lookupButton(ButtonType.OK)).fire();
                        break;
                    }
                }
            });
            button(buttonId).fire();
            return java.util.Objects.requireNonNull(message.get(), "Модальное окно не открылось");
        }
    }
}
