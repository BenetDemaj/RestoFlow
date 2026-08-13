package com.pulse.inventory.domain;

import com.pulse.tenants.domain.Tenant;
import jakarta.persistence.*;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "recipe_items")
public class RecipeItem {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @Column(nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recipe_id", nullable = false)
    private Recipe recipe;

    // EAGER: kur lexojmë recetën për zbritje, na duhet gjithmonë
    // edhe përbërësi. LAZY këtu do të prodhonte N+1 në rrugën e nxehtë.
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "ingredient_id", nullable = false)
    private Ingredient ingredient;

    @Column(nullable = false, precision = 14, scale = 3)
    private BigDecimal quantity;

    @Column(name = "waste_factor", nullable = false, precision = 6, scale = 4)
    private BigDecimal wasteFactor = BigDecimal.ZERO;

    protected RecipeItem() {
    }

    public RecipeItem(Tenant tenant, Recipe recipe, Ingredient ingredient,
                      BigDecimal quantity, BigDecimal wasteFactor) {
        if (quantity == null || quantity.signum() <= 0) {
            throw new IllegalArgumentException("Sasia duhet të jetë pozitive");
        }
        this.tenant = tenant;
        this.recipe = recipe;
        this.ingredient = ingredient;
        this.quantity = quantity;
        this.wasteFactor = wasteFactor == null ? BigDecimal.ZERO : wasteFactor;
    }

    public UUID getId() { return id; }
    public Recipe getRecipe() { return recipe; }
    public Ingredient getIngredient() { return ingredient; }
    public BigDecimal getQuantity() { return quantity; }
    public BigDecimal getWasteFactor() { return wasteFactor; }
}