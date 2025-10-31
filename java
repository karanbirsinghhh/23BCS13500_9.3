// File: SpringHibernateTransactionExample.java
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import org.hibernate.cfg.Configuration;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.hibernate.service.ServiceRegistry;

import org.springframework.context.annotation.*;
import org.springframework.stereotype.Repository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import org.springframework.orm.hibernate5.HibernateTransactionManager;

import jakarta.persistence.*;
import java.util.List;

// ===========================
// 1️⃣ ENTITY: Account
// ===========================
@Entity
@Table(name = "accounts")
class Account {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private double balance;

    public Account() {}
    public Account(String name, double balance) {
        this.name = name;
        this.balance = balance;
    }

    public int getId() { return id; }
    public String getName() { return name; }
    public double getBalance() { return balance; }

    public void setBalance(double balance) { this.balance = balance; }

    @Override
    public String toString() {
        return "Account [id=" + id + ", name=" + name + ", balance=" + balance + "]";
    }
}

// ===========================
// 2️⃣ DAO Layer
// ===========================
@Repository
class AccountDAO {
    private final SessionFactory sessionFactory;

    public AccountDAO(SessionFactory sessionFactory) {
        this.sessionFactory = sessionFactory;
    }

    public Account getAccount(int id) {
        Session session = sessionFactory.getCurrentSession();
        return session.get(Account.class, id);
    }

    public void updateAccount(Account account) {
        Session session = sessionFactory.getCurrentSession();
        session.merge(account);
    }

    public void createAccount(Account account) {
        Session session = sessionFactory.getCurrentSession();
        session.persist(account);
    }

    public List<Account> listAccounts() {
        Session session = sessionFactory.getCurrentSession();
        return session.createQuery("from Account", Account.class).list();
    }
}

// ===========================
// 3️⃣ SERVICE Layer
// ===========================
@Service
class BankingService {
    private final AccountDAO accountDAO;

    public BankingService(AccountDAO accountDAO) {
        this.accountDAO = accountDAO;
    }

    // Transactional ensures atomicity: rollback if any failure
    @Transactional
    public void transferMoney(int fromId, int toId, double amount) {
        Account from = accountDAO.getAccount(fromId);
        Account to = accountDAO.getAccount(toId);

        if (from == null || to == null) {
            throw new RuntimeException("Account not found!");
        }

        if (from.getBalance() < amount) {
            throw new RuntimeException("Insufficient balance!");
        }

        from.setBalance(from.getBalance() - amount);
        to.setBalance(to.getBalance() + amount);

        accountDAO.updateAccount(from);
        accountDAO.updateAccount(to);

        System.out.println("✅ Transfer successful: " + amount + " from " + from.getName() + " to " + to.getName());
    }

    @Transactional
    public void createAccount(String name, double balance) {
        accountDAO.createAccount(new Account(name, balance));
    }

    @Transactional(readOnly = true)
    public void showAllAccounts() {
        List<Account> accounts = accountDAO.listAccounts();
        System.out.println("📘 Current Accounts:");
        accounts.forEach(System.out::println);
    }
}

// ===========================
// 4️⃣ SPRING CONFIGURATION
// ===========================
@Configuration
@ComponentScan(basePackages = "com.example")
@EnableTransactionManagement
class AppConfig {

    @Bean
    public SessionFactory sessionFactory() {
        Configuration config = new Configuration();
        config.setProperty("hibernate.connection.driver_class", "com.mysql.cj.jdbc.Driver");
        config.setProperty("hibernate.connection.url", "jdbc:mysql://localhost:3306/bankdb");
        config.setProperty("hibernate.connection.username", "root");
        config.setProperty("hibernate.connection.password", "your_password");
        config.setProperty("hibernate.dialect", "org.hibernate.dialect.MySQLDialect");
        config.setProperty("hibernate.hbm2ddl.auto", "update");
        config.setProperty("hibernate.show_sql", "true");
        config.addAnnotatedClass(Account.class);

        ServiceRegistry registry = new StandardServiceRegistryBuilder()
                .applySettings(config.getProperties()).build();
        return config.buildSessionFactory(registry);
    }

    @Bean
    public AccountDAO accountDAO(SessionFactory sessionFactory) {
        return new AccountDAO(sessionFactory);
    }

    @Bean
    public BankingService bankingService(AccountDAO accountDAO) {
        return new BankingService(accountDAO);
    }

    @Bean
    public HibernateTransactionManager transactionManager(SessionFactory sessionFactory) {
        return new HibernateTransactionManager(sessionFactory);
    }
}

// ===========================
// 5️⃣ MAIN CLASS
// ===========================
public class SpringHibernateTransactionExample {
    public static void main(String[] args) {
        AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext(AppConfig.class);
        BankingService service = context.getBean(BankingService.class);

        try {
            // Create initial accounts
            service.createAccount("Alice", 1000.0);
            service.createAccount("Bob", 500.0);

            service.showAllAccounts();

            // Perform transaction
            service.transferMoney(1, 2, 200.0);

            service.showAllAccounts();

            // Force rollback (uncomment to test)
            // service.transferMoney(1, 2, 20000.0);

        } catch (Exception e) {
            System.out.println("❌ Transaction failed: " + e.getMessage());
        }

        context.close();
    }
}
