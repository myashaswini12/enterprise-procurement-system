package com.vidzai.procurement.controller;

import com.vidzai.procurement.exception.BadRequestException;
import com.vidzai.procurement.model.*;
import com.vidzai.procurement.repository.*;
import org.springframework.web.bind.annotation.*;
import java.util.List;

/** Departments, categories and users (master data). */
@RestController
@RequestMapping("/api")
public class MasterDataController {

    private final DepartmentRepository departments;
    private final CategoryRepository categories;
    private final UserRepository users;

    public MasterDataController(DepartmentRepository departments, CategoryRepository categories, UserRepository users) {
        this.departments = departments;
        this.categories = categories;
        this.users = users;
    }

    @GetMapping("/departments")
    public List<Department> departments() { return departments.findAll(); }

    @PostMapping("/departments")
    public Department addDepartment(@RequestBody Department d) {
        if (d.getName() == null || d.getName().isBlank()) throw new BadRequestException("Name is required");
        if (departments.existsByName(d.getName())) throw new BadRequestException("Department already exists");
        d.setId(null);
        return departments.save(d);
    }

    @GetMapping("/categories")
    public List<Category> categories() { return categories.findAll(); }

    @PostMapping("/categories")
    public Category addCategory(@RequestBody Category c) {
        if (c.getName() == null || c.getName().isBlank()) throw new BadRequestException("Name is required");
        if (categories.existsByName(c.getName())) throw new BadRequestException("Category already exists");
        c.setId(null);
        return categories.save(c);
    }

    @GetMapping("/users")
    public List<User> users() { return users.findAll(); }
}
