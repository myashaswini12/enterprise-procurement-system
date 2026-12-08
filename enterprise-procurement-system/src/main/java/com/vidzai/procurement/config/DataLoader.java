package com.vidzai.procurement.config;

import com.vidzai.procurement.model.*;
import com.vidzai.procurement.repository.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import java.time.LocalDateTime;

/** Runs once at startup: inserts demo data if the database is empty and hashes any old plain passwords. */
@Component
public class DataLoader implements CommandLineRunner {

    private final DepartmentRepository departments;
    private final CategoryRepository categories;
    private final UserRepository users;
    private final SupplierRepository suppliers;
    private final PasswordEncoder encoder;

    public DataLoader(DepartmentRepository departments, CategoryRepository categories,
                      UserRepository users, SupplierRepository suppliers, PasswordEncoder encoder) {
        this.departments = departments;
        this.categories = categories;
        this.users = users;
        this.suppliers = suppliers;
        this.encoder = encoder;
    }

    @Override
    public void run(String... args) {
        // upgrade from Milestone 2: passwords were plain text, BCrypt hashes start with "$2"
        for (User u : users.findAll()) {
            if (!u.getPassword().startsWith("$2")) {
                u.setPassword(encoder.encode(u.getPassword()));
                users.save(u);
            }
        }
        if (users.count() > 0) return;   // demo data already there

        Department eng = departments.save(new Department("Engineering"));
        Department fin = departments.save(new Department("Finance"));
        departments.save(new Department("Human Resources"));
        departments.save(new Department("Operations"));

        categories.save(new Category("IT Equipment"));
        categories.save(new Category("Office Supplies"));
        categories.save(new Category("Software Licenses"));
        categories.save(new Category("Facilities"));

        users.save(newUser("Alice Employee", "alice@company.com", Role.EMPLOYEE, eng));
        users.save(newUser("Bob Manager", "bob@company.com", Role.MANAGER, eng));
        users.save(newUser("Carol Finance", "carol@company.com", Role.FINANCE, fin));
        users.save(newUser("Dave Admin", "dave@company.com", Role.ADMIN, fin));

        suppliers.save(sample("TechNova Pvt Ltd", "sales@technova.com", "29ABCDE1234F1Z5", SupplierStatus.APPROVED, 4.5));
        suppliers.save(sample("OfficeMart", "hello@officemart.com", "27PQRSX5678L1Z2", SupplierStatus.APPROVED, 4.0));
        suppliers.save(sample("QuickParts Traders", "info@quickparts.com", "33LMNOP9012K1Z8", SupplierStatus.PENDING, 0.0));

        System.out.println(">>> Demo data loaded. Login: alice@company.com / pass123");
    }

    private User newUser(String name, String email, Role role, Department dept) {
        return new User(name, email, encoder.encode("pass123"), role, dept);
    }

    private Supplier sample(String name, String email, String tax, SupplierStatus status, double rating) {
        Supplier s = new Supplier();
        s.setName(name);
        s.setEmail(email);
        s.setTaxNumber(tax);
        s.setPhone("9876543210");
        s.setAddress("India");
        s.setStatus(status);
        s.setRating(rating);
        s.setCreatedAt(LocalDateTime.now());
        return s;
    }
}
