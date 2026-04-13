package com.tpo_api.haversack.config;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tpo_api.haversack.model.Cart;
import com.tpo_api.haversack.model.Category;
import com.tpo_api.haversack.model.Direccion;
import com.tpo_api.haversack.model.Product;
import com.tpo_api.haversack.model.ProductVariant;
import com.tpo_api.haversack.model.User;
import com.tpo_api.haversack.repository.CartRepository;
import com.tpo_api.haversack.repository.CategoryRepository;
import com.tpo_api.haversack.repository.ProductRepository;
import com.tpo_api.haversack.repository.ProductVariantRepository;
import com.tpo_api.haversack.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
@RequiredArgsConstructor
@Slf4j
public class DataInitializer implements CommandLineRunner {

    private final ProductRepository productRepository;
    private final ProductVariantRepository productVariantRepository;
    private final UserRepository userRepository;
    private final CartRepository cartRepository;
    private final CategoryRepository categoryRepository;
    private final PasswordEncoder passwordEncoder;
    private final ObjectMapper objectMapper;

    @Override
    public void run(String... args) throws Exception {
        loadInitialData();
    }

    private void loadInitialData() {
        try {
            ClassPathResource resource = new ClassPathResource("data.json");
            InputStream inputStream = resource.getInputStream();

            Map<String, Object> data = objectMapper.readValue(
                    inputStream,
                    new TypeReference<Map<String, Object>>() {}
            );

            loadCategories(data);
            loadProducts(data);
            loadUsers(data);

            log.info("Initial data loaded successfully");
        } catch (Exception e) {
            log.error("Error loading initial data: ", e);
            loadDefaultData();
        }
    }

    @SuppressWarnings("unchecked")
    private void loadCategories(Map<String, Object> data) {
        if (categoryRepository.count() == 0) {
            try {
                List<Map<String, Object>> productsData = (List<Map<String, Object>>) data.get("products");

                Set<String> uniqueCategories = new HashSet<>();
                for (Map<String, Object> productData : productsData) {
                    String categoryName = (String) productData.get("category");
                    if (categoryName != null) {
                        uniqueCategories.add(categoryName);
                    }
                }

                for (String categoryName : uniqueCategories) {
                    Category category = createCategory(categoryName);
                    categoryRepository.save(category);
                }

                log.info("Loaded {} categories", uniqueCategories.size());
            } catch (Exception e) {
                log.error("Error loading categories: ", e);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private void loadProducts(Map<String, Object> data) {
        log.info("Clearing existing products and variants...");
        productVariantRepository.deleteAll();
        productRepository.deleteAll();

        try {
            List<Map<String, Object>> productsData = (List<Map<String, Object>>) data.get("products");
            int variantCount = 0;

            for (Map<String, Object> productData : productsData) {
                String categoryName = (String) productData.get("category");
                List<String> colores = (List<String>) productData.get("colores");
                Object stockData = productData.get("stock");

                Integer totalStock = 0;
                if (stockData instanceof String stockString) {
                    try {
                        totalStock = Integer.parseInt(stockString);
                    } catch (NumberFormatException e) {
                        totalStock = 10;
                    }
                } else if (stockData instanceof Integer stockInt) {
                    totalStock = stockInt;
                }

                List<String> imagesList = (List<String>) productData.get("images");
                if (imagesList == null) {
                    imagesList = new ArrayList<>();
                }

                List<String> tagsList = (List<String>) productData.get("tags");
                if (tagsList == null) {
                    tagsList = new ArrayList<>();
                }

                Map<String, Object> productDataWithoutCategory = new HashMap<>(productData);
                productDataWithoutCategory.remove("category");
                productDataWithoutCategory.remove("colores");
                productDataWithoutCategory.remove("stock");
                productDataWithoutCategory.remove("quantity");
                productDataWithoutCategory.remove("images");
                productDataWithoutCategory.remove("tags");

                if (productDataWithoutCategory.get("image") == null && !imagesList.isEmpty()) {
                    productDataWithoutCategory.put("image", imagesList.get(0));
                }

                Product product = objectMapper.convertValue(productDataWithoutCategory, Product.class);
                product.setImages(new ArrayList<>(imagesList));
                product.setTags(new ArrayList<>(tagsList));
                product.setStock(totalStock);

                if (categoryName != null) {
                    Category category = categoryRepository.findByName(categoryName)
                            .orElseThrow(() -> new RuntimeException("Category not found: " + categoryName));
                    product.setCategory(category);
                }

                product = productRepository.save(product);

                if (colores != null && !colores.isEmpty()) {
                    int stockPorColor = totalStock / colores.size();
                    int stockExtra = totalStock % colores.size();

                    List<String> availableImages = product.getImages();
                    String mainImage = product.getImage();

                    for (int i = 0; i < colores.size(); i++) {
                        String color = colores.get(i);
                        ProductVariant variant = new ProductVariant();
                        variant.setProduct(product);
                        variant.setSku(product.getId() + "-" + color.toUpperCase().replaceAll("\\s+", "-"));
                        variant.setColor(color);
                        variant.setStock(stockPorColor + (i == 0 ? stockExtra : 0));
                        variant.setAvailable(true);
                        variant.setPriceModifier(0.0);

                        String variantImage = mainImage;
                        if (availableImages != null && !availableImages.isEmpty()) {
                            if (i < availableImages.size()) {
                                variantImage = availableImages.get(i);
                            } else {
                                variantImage = availableImages.get(i % availableImages.size());
                            }
                        }

                        variant.setImageUrl(variantImage);
                        productVariantRepository.save(variant);
                        variantCount++;
                    }
                } else {
                    ProductVariant defaultVariant = new ProductVariant();
                    defaultVariant.setProduct(product);
                    defaultVariant.setSku(product.getId() + "-DEFAULT");
                    defaultVariant.setColor("Default");
                    defaultVariant.setStock(totalStock);
                    defaultVariant.setAvailable(true);
                    defaultVariant.setPriceModifier(0.0);
                    defaultVariant.setImageUrl(product.getImage());

                    productVariantRepository.save(defaultVariant);
                    variantCount++;
                }
            }

            log.info("Loaded {} products with {} variants", productsData.size(), variantCount);
        } catch (Exception e) {
            log.error("Error loading products: ", e);
        }
    }

    @SuppressWarnings("unchecked")
    private void loadUsers(Map<String, Object> data) {
        if (userRepository.count() == 0) {
            try {
                List<Map<String, Object>> usersData = (List<Map<String, Object>>) data.get("users");

                for (Map<String, Object> userData : usersData) {
                    User user = new User();
                    user.setEmail((String) userData.get("email"));
                    user.setPassword(passwordEncoder.encode((String) userData.get("password")));
                    user.setNombre((String) userData.get("nombre"));
                    user.setApellido((String) userData.get("apellido"));
                    user.setUsuario((String) userData.get("usuario"));
                    user.setName((String) userData.get("name"));
                    user.setPhone((String) userData.get("phone"));

                    String addressString = (String) userData.get("address");
                    if (addressString != null) {
                        Direccion direccion = new Direccion();
                        direccion.setCalle(addressString);
                        user.setDireccion(direccion);
                    }

                    String roleString = (String) userData.get("role");
                    if (roleString != null) {
                        try {
                            user.setRole(User.Role.valueOf(roleString.toUpperCase()));
                        } catch (IllegalArgumentException e) {
                            log.warn("Invalid role '{}' for user {}, defaulting to USER", roleString, user.getEmail());
                            user.setRole(User.Role.USER);
                        }
                    } else {
                        user.setRole(User.Role.USER);
                    }

                    user = userRepository.save(user);
                    ensureCart(user);
                }

                log.info("Loaded {} users", usersData.size());
            } catch (Exception e) {
                log.error("Error loading users: ", e);
            }
        }
    }

    private void loadDefaultData() {
        loadDefaultCategories();
        loadDefaultProducts();

        if (userRepository.count() == 0) {
            User admin = new User();
            admin.setEmail("admin@haversack.com");
            admin.setPassword(passwordEncoder.encode("admin123"));
            admin.setNombre("Admin");
            admin.setApellido("User");
            admin.setUsuario("admin");
            admin.setName("Admin User");
            admin.setPhone("+54 11 0000-0000");

            Direccion adminDireccion = new Direccion();
            adminDireccion.setCalle("Admin Address");
            admin.setDireccion(adminDireccion);

            admin.setRole(User.Role.ADMIN);
            admin = userRepository.save(admin);
            ensureCart(admin);

            User testUser = new User();
            testUser.setEmail("test@haversack.com");
            testUser.setPassword(passwordEncoder.encode("test123"));
            testUser.setNombre("Test");
            testUser.setApellido("User");
            testUser.setUsuario("testuser");
            testUser.setName("Test User");
            testUser.setPhone("+54 11 0000-0000");

            Direccion testDireccion = new Direccion();
            testDireccion.setCalle("Test Address");
            testUser.setDireccion(testDireccion);

            testUser.setRole(User.Role.USER);
            testUser = userRepository.save(testUser);
            ensureCart(testUser);

            User superAdmin = new User();
            superAdmin.setEmail("superadmin@haversack.com");
            superAdmin.setPassword(passwordEncoder.encode("superadmin123"));
            superAdmin.setNombre("Super");
            superAdmin.setApellido("Admin");
            superAdmin.setUsuario("superadmin");
            superAdmin.setName("Super Admin");
            superAdmin.setPhone("+54 11 1111-1111");

            Direccion superAdminDireccion = new Direccion();
            superAdminDireccion.setCalle("Super Admin Address");
            superAdmin.setDireccion(superAdminDireccion);

            superAdmin.setRole(User.Role.SUPERADMIN);
            superAdmin = userRepository.save(superAdmin);
            ensureCart(superAdmin);

            log.info("Loaded default users");
        }
    }

    private void loadDefaultCategories() {
        if (categoryRepository.count() == 0) {
            categoryRepository.save(createCategory("Rock"));
            categoryRepository.save(createCategory("Pop"));
            categoryRepository.save(createCategory("Clasicos"));

            log.info("Loaded 3 default categories");
        }
    }

    private Category createCategory(String name) {
        Category category = new Category();
        category.setName(name);
        category.setActive(true);
        category.setDescription(getCategoryDescription(name));
        return category;
    }

    private String getCategoryDescription(String name) {
        return switch (name) {
            case "Rock" -> "Vinilos de rock clasico, alternativo y progresivo";
            case "Pop" -> "Vinilos de pop clasico y contemporaneo";
            case "Clasicos" -> "Vinilos de musica clasica y repertorio sinfonico";
            default -> "Vinilos disponibles en el catalogo";
        };
    }

    private void ensureCart(User user) {
        cartRepository.findByUser_Id(user.getId())
                .orElseGet(() -> {
                    Cart cart = new Cart();
                    cart.setUser(user);
                    return cartRepository.save(cart);
                });
    }

    private void loadDefaultProducts() {
        if (productRepository.count() == 0) {
            Category rock = categoryRepository.findByName("Rock").orElse(null);
            Category pop = categoryRepository.findByName("Pop").orElse(null);
            Category clasicos = categoryRepository.findByName("Clasicos").orElse(null);

            int productCount = 0;
            int variantCount = 0;

            if (rock != null) {
                Product p1 = new Product();
                p1.setId("dark-side-moon");
                p1.setName("Pink Floyd - The Dark Side of the Moon");
                p1.setDescription("Vinilo de rock progresivo en edicion remasterizada de 180 gramos.");
                p1.setPrice(42000.0);
                p1.setStock(25);
                p1.setCategory(rock);
                p1.setImage("/img/vinilos/rock/dark-side-main.jpg");
                productRepository.save(p1);
                productCount++;

                ProductVariant v1 = new ProductVariant();
                v1.setProduct(p1);
                v1.setSku("ROCK-001-BLK");
                v1.setColor("Negro 180g");
                v1.setStock(15);
                v1.setAvailable(true);
                v1.setPriceModifier(0.0);
                v1.setImageUrl("/img/vinilos/rock/dark-side-main.jpg");
                productVariantRepository.save(v1);
                variantCount++;

                ProductVariant v2 = new ProductVariant();
                v2.setProduct(p1);
                v2.setSku("ROCK-001-RED");
                v2.setColor("Rojo marmolado");
                v2.setStock(10);
                v2.setAvailable(true);
                v2.setPriceModifier(0.0);
                v2.setImageUrl("/img/vinilos/rock/dark-side-back.jpg");
                productVariantRepository.save(v2);
                variantCount++;
            }

            if (rock != null) {
                Product p2 = new Product();
                p2.setId("zeppelin-iv");
                p2.setName("Led Zeppelin - IV");
                p2.setDescription("Vinilo esencial del hard rock con presentacion especial para coleccion.");
                p2.setPrice(39000.0);
                p2.setStock(20);
                p2.setCategory(rock);
                p2.setImage("/img/vinilos/rock/zeppelin-iv-main.jpg");
                productRepository.save(p2);
                productCount++;

                ProductVariant v3 = new ProductVariant();
                v3.setProduct(p2);
                v3.setSku("ROCK-002-BLK");
                v3.setColor("Negro 180g");
                v3.setStock(8);
                v3.setAvailable(true);
                v3.setPriceModifier(0.0);
                v3.setImageUrl("/img/vinilos/rock/zeppelin-iv-main.jpg");
                productVariantRepository.save(v3);
                variantCount++;

                ProductVariant v4 = new ProductVariant();
                v4.setProduct(p2);
                v4.setSku("ROCK-002-GLD");
                v4.setColor("Dorado");
                v4.setStock(12);
                v4.setAvailable(true);
                v4.setPriceModifier(0.0);
                v4.setImageUrl("/img/vinilos/rock/zeppelin-iv-back.jpg");
                productVariantRepository.save(v4);
                variantCount++;
            }

            if (pop != null) {
                Product p3 = new Product();
                p3.setId("thriller");
                p3.setName("Michael Jackson - Thriller");
                p3.setDescription("Vinilo pop remasterizado con audio de alta fidelidad.");
                p3.setPrice(41000.0);
                p3.setStock(35);
                p3.setCategory(pop);
                p3.setImage("/img/vinilos/pop/thriller-main.jpg");
                productRepository.save(p3);
                productCount++;

                ProductVariant v5 = new ProductVariant();
                v5.setProduct(p3);
                v5.setSku("POP-001-BLK");
                v5.setColor("Negro 180g");
                v5.setStock(20);
                v5.setAvailable(true);
                v5.setPriceModifier(0.0);
                v5.setImageUrl("/img/vinilos/pop/thriller-main.jpg");
                productVariantRepository.save(v5);
                variantCount++;

                ProductVariant v6 = new ProductVariant();
                v6.setProduct(p3);
                v6.setSku("POP-001-WHT");
                v6.setColor("Blanco perlado");
                v6.setStock(15);
                v6.setAvailable(true);
                v6.setPriceModifier(0.0);
                v6.setImageUrl("/img/vinilos/pop/thriller-back.jpg");
                productVariantRepository.save(v6);
                variantCount++;
            }

            if (pop != null) {
                Product p4 = new Product();
                p4.setId("future-nostalgia");
                p4.setName("Dua Lipa - Future Nostalgia");
                p4.setDescription("Vinilo pop contemporaneo con una edicion especial de color.");
                p4.setPrice(44000.0);
                p4.setStock(45);
                p4.setCategory(pop);
                p4.setImage("/img/vinilos/pop/future-nostalgia-main.jpg");
                productRepository.save(p4);
                productCount++;

                ProductVariant v7 = new ProductVariant();
                v7.setProduct(p4);
                v7.setSku("POP-002-BLK");
                v7.setColor("Negro 180g");
                v7.setStock(25);
                v7.setAvailable(true);
                v7.setPriceModifier(0.0);
                v7.setImageUrl("/img/vinilos/pop/future-nostalgia-main.jpg");
                productVariantRepository.save(v7);
                variantCount++;

                ProductVariant v8 = new ProductVariant();
                v8.setProduct(p4);
                v8.setSku("POP-002-YLW");
                v8.setColor("Amarillo neon");
                v8.setStock(20);
                v8.setAvailable(true);
                v8.setPriceModifier(0.0);
                v8.setImageUrl("/img/vinilos/pop/future-nostalgia-back.jpg");
                productVariantRepository.save(v8);
                variantCount++;
            }

            if (clasicos != null) {
                Product p5 = new Product();
                p5.setId("vivaldi-seasons");
                p5.setName("Vivaldi - Las Cuatro Estaciones");
                p5.setDescription("Vinilo de repertorio barroco con prensado premium.");
                p5.setPrice(36000.0);
                p5.setStock(15);
                p5.setCategory(clasicos);
                p5.setImage("/img/vinilos/clasicos/vivaldi-main.jpg");
                productRepository.save(p5);
                productCount++;

                ProductVariant v9 = new ProductVariant();
                v9.setProduct(p5);
                v9.setSku("CLA-001-BLK");
                v9.setColor("Negro 180g");
                v9.setStock(9);
                v9.setAvailable(true);
                v9.setPriceModifier(0.0);
                v9.setImageUrl("/img/vinilos/clasicos/vivaldi-main.jpg");
                productVariantRepository.save(v9);
                variantCount++;

                ProductVariant v10 = new ProductVariant();
                v10.setProduct(p5);
                v10.setSku("CLA-001-GRN");
                v10.setColor("Verde esmeralda");
                v10.setStock(6);
                v10.setAvailable(true);
                v10.setPriceModifier(0.0);
                v10.setImageUrl("/img/vinilos/clasicos/vivaldi-back.jpg");
                productVariantRepository.save(v10);
                variantCount++;
            }

            if (clasicos != null) {
                Product p6 = new Product();
                p6.setId("beethoven-nine");
                p6.setName("Beethoven - Sinfonia No. 9");
                p6.setDescription("Vinilo doble sinfonico pensado para una seccion de clasicos de alta gama.");
                p6.setPrice(47000.0);
                p6.setStock(12);
                p6.setCategory(clasicos);
                p6.setImage("/img/vinilos/clasicos/beethoven-nine-main.jpg");
                productRepository.save(p6);
                productCount++;

                ProductVariant v11 = new ProductVariant();
                v11.setProduct(p6);
                v11.setSku("CLA-002-BLK");
                v11.setColor("Negro doble");
                v11.setStock(7);
                v11.setAvailable(true);
                v11.setPriceModifier(0.0);
                v11.setImageUrl("/img/vinilos/clasicos/beethoven-nine-main.jpg");
                productVariantRepository.save(v11);
                variantCount++;

                ProductVariant v12 = new ProductVariant();
                v12.setProduct(p6);
                v12.setSku("CLA-002-SLV");
                v12.setColor("Plateado");
                v12.setStock(5);
                v12.setAvailable(true);
                v12.setPriceModifier(0.0);
                v12.setImageUrl("/img/vinilos/clasicos/beethoven-nine-back.jpg");
                productVariantRepository.save(v12);
                variantCount++;
            }

            log.info("Loaded {} default products with {} variants", productCount, variantCount);
        }
    }
}
