package com.pulse.inventory.api;

import com.pulse.inventory.service.InventoryService;
import com.pulse.shared.security.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import com.pulse.inventory.service.StockService;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/inventory")
public class InventoryController {

    private final InventoryService service;
    private final StockService stock;

    public InventoryController(InventoryService service, StockService stock) {
        this.service = service;
        this.stock = stock;
    }

    // ---------------- Përbërësit ----------------

    @GetMapping("/ingredients")
    @PreAuthorize("hasAnyRole('OWNER','MANAGER','KITCHEN')")
    public List<IngredientResponse> ingredients(CurrentUser user) {
        return service.listIngredients(user.tenantId()).stream()
                .map(IngredientResponse::from)
                .toList();
    }

    @PostMapping("/ingredients")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('OWNER','MANAGER')")
    public IngredientResponse createIngredient(@Valid @RequestBody CreateIngredientRequest request,
                                               CurrentUser user) {
        return IngredientResponse.from(service.createIngredient(
                user.tenantId(), request.name(), request.baseUnit(), request.category(),
                request.lowStockThreshold(), request.shelfLifeDays(), request.isPrepItem()));
    }

    // ---------------- Recetat ----------------

    @PostMapping("/recipes")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('OWNER','MANAGER')")
    public RecipeResponse createRecipe(@Valid @RequestBody CreateRecipeRequest request,
                                       CurrentUser user) {
        return RecipeResponse.from(service.createRecipe(user.tenantId(), request));
    }

    @GetMapping("/recipes/{id}")
    @PreAuthorize("hasAnyRole('OWNER','MANAGER','KITCHEN')")
    public RecipeResponse recipe(@PathVariable UUID id, CurrentUser user) {
        return RecipeResponse.from(service.findRecipe(id, user.tenantId()));
    }

    @GetMapping("/recipes")
    @PreAuthorize("hasAnyRole('OWNER','MANAGER','KITCHEN')")
    public List<RecipeResponse> recipesForProduct(@RequestParam UUID productId,
                                                  CurrentUser user) {
        return service.recipesForProduct(user.tenantId(), productId).stream()
                .map(r -> RecipeResponse.from(service.findRecipe(r.getId(), user.tenantId())))
                .toList();
    }

    // ---------------- Stoku ----------------

    @GetMapping("/stock")
    @PreAuthorize("hasAnyRole('OWNER','MANAGER','KITCHEN')")
    public List<StockLevelResponse> stockLevels(@RequestParam UUID locationId,
                                                CurrentUser user) {
        if (!user.canAccessLocation(locationId)) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Nuk keni qasje te ky lokacion");
        }
        return service.stockAt(locationId).stream()
                .map(r -> StockLevelResponse.from(r.level(), r.ingredientName(), r.baseUnit()))
                .toList();
    }

    @PostMapping("/stock/receive")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('OWNER','MANAGER')")
    public void receive(@Valid @RequestBody ReceiveStockRequest request, CurrentUser user) {
        stock.receiveStock(user.tenantId(), request.locationId(), request.ingredientId(),
                request.quantity(), request.unitCost(), user.userId(), request.note());
    }
}