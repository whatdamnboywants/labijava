package ui;

import exception.DataAccessException;
import exception.DuplicateSubscriptionException;
import exception.InsuficientFundsException;
import exception.InvalidEmailException;
import exception.InvalidSubscriptionException;
import exception.PromoCodeExpiredException;
import exception.SubscriptionNotFoundException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.stream.Collectors;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import licenseserver.LicenseServer;
import licenseserver.PaymentReceipt;
import model.CloudSync;
import model.CorporateSubscription;
import model.SoftwareLicense;
import model.UserSubscription;

public class MainController {
    @FXML private TableView<SoftwareLicense> table;
    @FXML private TableColumn<SoftwareLicense, Void> indexCol;
    @FXML private TableColumn<SoftwareLicense, String> emailCol, phoneCol, ownerCol, typeCol, planCol, optionsCol, statusCol;
    @FXML private TableColumn<SoftwareLicense, Double> priceCol;
    @FXML private TextField payEmail, email, phone, owner, software, basePrice, balance, seats;
    @FXML private ComboBox<String> type, plan;
    @FXML private CheckBox cloud, support, archive;
    @FXML private Label clientCount, revenue;

    private static final Locale RU = Locale.forLanguageTag("ru-RU");
    private final ObservableList<SoftwareLicense> rows = FXCollections.observableArrayList();
    private LicenseServer server;

    @FXML
    private void initialize() {
        type.getItems().setAll("USER", "CORPORATE");
        plan.getItems().setAll("BASIC", "STANDARD", "PREMIUM");
        type.setValue("USER");
        plan.setValue("STANDARD");
        seats.disableProperty().bind(type.valueProperty().isNotEqualTo("CORPORATE"));
        table.setItems(rows);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.getSelectionModel().selectedItemProperty().addListener((obs, previous, selected) -> {
            if (selected != null) {
                payEmail.setText(selected.getEmail());
            }
        });

        textColumn(emailCol, SoftwareLicense::getEmail);
        textColumn(phoneCol, s -> s.getPhone() == null ? "—" : s.getPhone());
        textColumn(ownerCol, SoftwareLicense::getOwnerName);
        textColumn(typeCol, s -> s instanceof CorporateSubscription ? "Корпоративная" : "Личная");
        textColumn(planCol, SoftwareLicense::getPlanName);
        textColumn(optionsCol, s -> s.getAppliedSyncs().isEmpty() ? "—" : s.getAppliedSyncs().stream()
                .map(CloudSync::getSyncPlanName).collect(Collectors.joining(", ")));
        textColumn(statusCol, s -> s.isPaid() ? "Оплачено" : "Не оплачено");
        indexCol.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(Void value, boolean empty) {
                super.updateItem(value, empty);
                setText(empty ? null : Integer.toString(getIndex() + 1));
            }
        });
        priceCol.setCellValueFactory(cell -> {
            try {
                return new ReadOnlyObjectWrapper<>(cell.getValue().calculateSoftwarePrice());
            } catch (PromoCodeExpiredException e) {
                return new ReadOnlyObjectWrapper<>(null);
            }
        });
        priceCol.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(Double value, boolean empty) {
                super.updateItem(value, empty);
                setText(empty ? null : value == null ? "Промокод истёк" : money(value));
            }
        });
        statusCol.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String value, boolean empty) {
                super.updateItem(value, empty);
                setText(empty ? null : value);
                setStyle(!empty && "Оплачено".equals(value) ? "-fx-text-fill: #216956; -fx-font-weight: bold;" : "");
            }
        });
    }

    private void textColumn(TableColumn<SoftwareLicense, String> column, Function<SoftwareLicense, String> getter) {
        column.setCellValueFactory(c -> new ReadOnlyStringWrapper(getter.apply(c.getValue())));
    }

    public void setLicenseServer(LicenseServer server) {
        this.server = server;
        refreshData();
    }

    private void refreshData() {
        try {
            List<SoftwareLicense> current = server.getAllSubscriptions();
            double total = server.calculateTotalRevenue();
            rows.setAll(current);
            table.sort();
            clientCount.setText("Клиентов  " + current.size());
            revenue.setText("Прогноз выручки  " + money(total) + " ₽");
        } catch (DataAccessException e) {
            alert(Alert.AlertType.ERROR, "Не удалось обновить таблицу", e.getMessage());
        }
    }

    @FXML
    private void register() {
        try {
            double price = number(basePrice, "Базовая цена");
            double initialBalance = number(balance, "Начальный баланс");
            String product = software.getText().strip();
            SoftwareLicense license = "CORPORATE".equals(type.getValue())
                    ? new CorporateSubscription(product, price, plan.getValue(), initialBalance, seatCount())
                    : new UserSubscription(product, price, plan.getValue(), initialBalance);
            license.setOwnerName(owner.getText().strip());
            license.setPhone(phone.getText());
            if (cloud.isSelected()) license.addSync(new CloudSync("Облачная копия", 150));
            if (support.isSelected()) license.addSync(new CloudSync("Поддержка", 100));
            if (archive.isSelected()) license.addSync(new CloudSync("Архив версий", 50));
            server.registerSubscription(email.getText(), license);
        } catch (NumberFormatException | InvalidSubscriptionException | InvalidEmailException
                 | DuplicateSubscriptionException | DataAccessException e) {
            alert(Alert.AlertType.ERROR, "Регистрация не выполнена", e.getMessage());
            return;
        }
        clearForm();
        refreshData();
    }

    private int seatCount() {
        try {
            return Integer.parseInt(seats.getText().strip());
        } catch (NumberFormatException e) {
            throw new NumberFormatException("В поле «Рабочих мест» введите целое число.");
        }
    }

    private static double number(TextField field, String label) {
        try {
            return new BigDecimal(field.getText().strip().replace(',', '.')).doubleValue();
        } catch (NumberFormatException e) {
            throw new NumberFormatException("В поле «" + label + "» введите число, например 250,50.");
        }
    }

    private void clearForm() {
        email.clear();
        phone.clear();
        owner.clear();
        software.setText("Лицензия на ПО");
        basePrice.clear();
        balance.setText("5000");
        type.setValue("USER");
        plan.setValue("STANDARD");
        seats.setText("1");
        cloud.setSelected(false);
        support.setSelected(false);
        archive.setSelected(false);
    }

    @FXML
    private void pay() {
        String address = payEmail.getText().strip();
        if (address.isEmpty()) {
            SoftwareLicense selected = table.getSelectionModel().getSelectedItem();
            if (selected == null) {
                alert(Alert.AlertType.WARNING, "Выберите лицензию", "Выберите строку в таблице или введите email для оплаты.");
                return;
            }
            address = selected.getEmail();
        }
        PaymentReceipt receipt;
        try {
            receipt = server.processPaymentByEmail(address);
        } catch (SubscriptionNotFoundException | PromoCodeExpiredException | InsuficientFundsException
                 | InvalidEmailException | InvalidSubscriptionException | DataAccessException e) {
            alert(Alert.AlertType.ERROR, "Оплата не выполнена", e.getMessage());
            return;
        }
        refreshData();
        String channels = receipt.smsSent() ? "Email и SMS" : "Email";
        alert(Alert.AlertType.INFORMATION, "Оплата проведена",
                String.format(RU, "%s%nСписано %s ₽. Остаток %s ₽.%n%s — отправка запущена, см. журнал.",
                        receipt.email(), money(receipt.amount()), money(receipt.balance()), channels));
    }

    private static String money(double value) {
        return String.format(RU, "%,.2f", value);
    }

    private void alert(Alert.AlertType type, String title, String message) {
        Alert dialog = new Alert(type);
        dialog.initOwner(table.getScene().getWindow());
        dialog.setTitle(title);
        dialog.setHeaderText(title);
        dialog.setContentText(message);
        dialog.showAndWait();
    }
}
