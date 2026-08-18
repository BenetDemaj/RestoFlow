package com.pulse;

import com.pulse.inventory.domain.Ingredient;
import com.pulse.inventory.domain.Recipe;
import com.pulse.inventory.domain.RecipeItem;
import com.pulse.inventory.repository.IngredientRepository;
import com.pulse.inventory.repository.RecipeRepository;
import com.pulse.inventory.service.StockService;
import com.pulse.menu.domain.Category;
import com.pulse.menu.domain.Product;
import com.pulse.menu.domain.ProductVariant;
import com.pulse.menu.repository.CategoryRepository;
import com.pulse.menu.repository.ProductRepository;
import com.pulse.shared.tenant.TenantContext;
import com.pulse.tax.domain.TaxGroup;
import com.pulse.tax.domain.TaxRate;
import com.pulse.tax.repository.TaxGroupRepository;
import com.pulse.tax.repository.TaxRateRepository;
import com.pulse.tenants.domain.Address;
import com.pulse.tenants.domain.Location;
import com.pulse.tenants.domain.Tenant;
import com.pulse.tenants.repository.LocationRepository;
import com.pulse.tenants.repository.TenantRepository;
import com.pulse.users.domain.Role;
import com.pulse.users.domain.User;
import com.pulse.users.domain.UserRole;
import com.pulse.users.repository.RoleRepository;
import com.pulse.users.repository.UserRepository;
import com.pulse.users.repository.UserRoleRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

/**
 * Ndërton skenarin bazë të testeve: një restorant me një picë, katër
 * përbërës, receta për dy variante, taksat e Teksasit, dhe stok fillestar.
 *
 * PA @Transactional me qëllim.
 *
 * TenantAwareDataSource e lexon kontekstin kur MERR lidhjen me databazën,
 * dhe atë e merr Spring në fillim të një metode transaksionale. Nëse
 * build() do të ishte @Transactional, lidhja do të merrej para se
 * TenantContext.set() të ekzekutohej — dhe RLS do t'i refuzonte të
 * gjitha insertimet me "new row violates row-level security policy".
 *
 * Pa transaksion të jashtëm, çdo repository.save() hap të vetin dhe
 * merr një lidhje të re — pas vendosjes së kontekstit. Për të dhëna
 * testi kjo është plotësisht e mjaftueshme: çdo test pastron tabelat
 * në fillim, pra një ndërprerje në mes s'lë gjendje të papastër.
 *
 * Mund të thirret disa herë brenda një testi për të krijuar tenant-ë
 * të pavarur — pikërisht ajo që i duhet testeve të izolimit.
 */
@Component
public class TestDataBuilder {

    private static final UUID OWNER_ROLE_ID =
            UUID.fromString("00000000-0000-7000-8000-000000000001");

    private final TenantRepository tenants;
    private final LocationRepository locations;
    private final UserRepository users;
    private final UserRoleRepository userRoles;
    private final RoleRepository roles;
    private final CategoryRepository categories;
    private final ProductRepository products;
    private final IngredientRepository ingredients;
    private final RecipeRepository recipes;
    private final TaxGroupRepository taxGroups;
    private final TaxRateRepository taxRates;
    private final StockService stock;
    private final PasswordEncoder encoder;

    public TestDataBuilder(TenantRepository tenants, LocationRepository locations,
                           UserRepository users, UserRoleRepository userRoles,
                           RoleRepository roles, CategoryRepository categories,
                           ProductRepository products, IngredientRepository ingredients,
                           RecipeRepository recipes, TaxGroupRepository taxGroups,
                           TaxRateRepository taxRates, StockService stock,
                           PasswordEncoder encoder) {
        this.tenants = tenants;
        this.locations = locations;
        this.users = users;
        this.userRoles = userRoles;
        this.roles = roles;
        this.categories = categories;
        this.products = products;
        this.ingredients = ingredients;
        this.recipes = recipes;
        this.taxGroups = taxGroups;
        this.taxRates = taxRates;
        this.stock = stock;
        this.encoder = encoder;
    }

    /** Gjithçka që i duhet një testi të zinxhirit porosi→stok. */
    public record Scenario(
            UUID tenantId, UUID locationId, UUID ownerId,
            UUID productId, UUID smallVariantId, UUID largeVariantId,
            UUID flourId, UUID cheeseId, UUID sauceId, UUID saltId,
            UUID taxGroupId
    ) { }

    public Scenario build() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        // Tenanti krijohet i pari dhe pa kontekst: politika e tabelës
        // tenants e lejon insertimin (WITH CHECK true), sepse një tenant
        // i ri s'mund ta ketë ende kontekstin e vet.
        Tenant tenant = tenants.save(new Tenant("Bella Napoli", "bella-" + suffix));

        // Nga këtu tutje çdo shkrim prek tabela nën Row-Level Security.
        TenantContext.set(tenant.getId());

        Location location = locations.save(new Location(
                tenant, "Downtown",
                new Address("412 Main St", "Austin", "Travis", "TX", "78701"),
                "America/Chicago", LocalTime.of(4, 0)));

        // Email unik për çdo skenar: constraint-i është unik brenda
        // tenantit, por dy skenarë në një test janë dy tenant-ë.
        User owner = new User(tenant, "Benet Demaj", "owner-" + suffix + "@test.com");
        owner.setPasswordHash(encoder.encode("fjalekalim123"));
        owner = users.save(owner);

        userRoles.save(new UserRole(tenant, owner, ownerRole(), null));

        // ---- Taksat: Teksasi, katër juridiksione, gjithsej 8.75% ----
        TaxGroup group = taxGroups.save(
                new TaxGroup(tenant, "PREPARED_FOOD", "Ushqim i përgatitur", true));

        LocalDate from = LocalDate.now().minusDays(1);
        taxRates.save(new TaxRate(tenant, group.getId(), null, "STATE", "Texas",
                new BigDecimal("0.0625"), null, false, from));
        taxRates.save(new TaxRate(tenant, group.getId(), null, "COUNTY", "Travis County",
                new BigDecimal("0.005"), null, false, from));
        taxRates.save(new TaxRate(tenant, group.getId(), null, "CITY", "Austin",
                new BigDecimal("0.01"), null, false, from));
        taxRates.save(new TaxRate(tenant, group.getId(), null, "SPECIAL", "Capital Metro",
                new BigDecimal("0.01"), null, false, from));

        // ---- Menuja ----
        Category category = categories.save(new Category(tenant, "Pica", 1));

        Product pizza = new Product(tenant, "Pica Margherita", new BigDecimal("8.50"));
        pizza.assignCategory(category);
        pizza.assignTaxGroup(group.getId());
        pizza.addVariant(new ProductVariant(
                tenant, pizza, "E vogël", BigDecimal.ZERO, true, 1));
        pizza.addVariant(new ProductVariant(
                tenant, pizza, "E madhe", new BigDecimal("4.00"), false, 3));
        pizza = products.save(pizza);

        UUID smallId = variantId(pizza, "E vogël");
        UUID largeId = variantId(pizza, "E madhe");

        // ---- Përbërësit ----
        Ingredient flour = ingredients.save(new Ingredient(tenant, "Miell", "g"));
        Ingredient cheese = ingredients.save(new Ingredient(tenant, "Djathë", "g"));
        Ingredient sauce = ingredients.save(new Ingredient(tenant, "Salcë", "g"));
        Ingredient salt = ingredients.save(new Ingredient(tenant, "Kripë", "g"));

        // ---- Recetat: e madhja ha më shumë se e vogla ----
        saveRecipe(tenant, pizza.getId(), smallId,
                flour, "200", cheese, "120", sauce, "80", salt, "3");
        saveRecipe(tenant, pizza.getId(), largeId,
                flour, "350", cheese, "200", sauce, "130", salt, "5");

        // ---- Stoku fillestar me kosto të njohura ----
        UUID uid = owner.getId();
        UUID tid = tenant.getId();
        UUID lid = location.getId();

        stock.receiveStock(tid, lid, flour.getId(),
                new BigDecimal("25000"), new BigDecimal("0.0012"), uid, "test");
        stock.receiveStock(tid, lid, cheese.getId(),
                new BigDecimal("10000"), new BigDecimal("0.0089"), uid, "test");
        stock.receiveStock(tid, lid, sauce.getId(),
                new BigDecimal("8000"), new BigDecimal("0.0031"), uid, "test");
        stock.receiveStock(tid, lid, salt.getId(),
                new BigDecimal("2000"), new BigDecimal("0.0004"), uid, "test");

        return new Scenario(tid, lid, uid,
                pizza.getId(), smallId, largeId,
                flour.getId(), cheese.getId(), sauce.getId(), salt.getId(),
                group.getId());
    }

    /**
     * Rolin e merr nga migrimi, ose e krijon nëse pastrimi i testeve
     * e ka fshirë. Një test nuk duhet të varet nga gjendja e mëparshme
     * e databazës — prandaj nuk thërrasim orElseThrow.
     */
    private Role ownerRole() {
        return roles.findByCodeAndTenantIdIsNull("OWNER")
                .orElseThrow(() -> new IllegalStateException(
                        "Rolet e sistemit mungojnë te databaza e testeve — "
                                + "riaplikoji migrimet ose futi me dorë"));
    }

    private UUID variantId(Product product, String name) {
        return product.getVariants().stream()
                .filter(v -> v.getName().equals(name))
                .findFirst()
                .orElseThrow()
                .getId();
    }

    private void saveRecipe(Tenant tenant, UUID productId, UUID variantId,
                            Ingredient a, String qa, Ingredient b, String qb,
                            Ingredient c, String qc, Ingredient d, String qd) {
        Recipe recipe = Recipe.forProduct(tenant, productId, variantId);
        recipe.addItem(new RecipeItem(tenant, recipe, a, new BigDecimal(qa), null));
        recipe.addItem(new RecipeItem(tenant, recipe, b, new BigDecimal(qb), null));
        recipe.addItem(new RecipeItem(tenant, recipe, c, new BigDecimal(qc), null));
        recipe.addItem(new RecipeItem(tenant, recipe, d, new BigDecimal(qd), null));
        recipes.save(recipe);
    }
}