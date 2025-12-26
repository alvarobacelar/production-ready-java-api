package com.parolaraul.recipeapi.service.impl;

import com.parolaraul.recipeapi.domain.Ingredient_;
import com.parolaraul.recipeapi.domain.Recipe;
import com.parolaraul.recipeapi.domain.Recipe_;
import com.parolaraul.recipeapi.repository.RecipeRepository;
import com.parolaraul.recipeapi.service.RecipeQBService;
import com.parolaraul.recipeapi.service.criteria.QueryBuilderService;
import com.parolaraul.recipeapi.service.criteria.RecipeCriteria;
import com.parolaraul.recipeapi.service.dto.RecipeDTO;
import com.parolaraul.recipeapi.service.mapper.RecipeMapper;
import jakarta.persistence.criteria.JoinType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.opentelemetry.api.trace.Span;

import java.util.List;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class RecipeQBServiceImpl extends QueryBuilderService<Recipe> implements RecipeQBService {

    private final Logger log = LoggerFactory.getLogger(RecipeQBService.class);
    private final RecipeRepository recipeRepository;
    private final RecipeMapper recipeMapper;

    public RecipeQBServiceImpl(RecipeRepository recipeRepository, RecipeMapper recipeMapper) {
        this.recipeRepository = recipeRepository;
        this.recipeMapper = recipeMapper;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<RecipeDTO> findByCriteria(RecipeCriteria criteria, Pageable pageable) {
        log.debug("Request to find Recipes by criteria: " + criteria);

        // --- OpenTelemetry: Contexto da Busca ---
        Span span = Span.current();
        span.setAttribute("context.recipe.search.action", "find_by_criteria");
        span.setAttribute("db.page.number", pageable.getPageNumber());
        span.setAttribute("db.page.size", pageable.getPageSize());

        // Identifica quais filtros estão sendo usados (útil para otimizar índices de BD)
        if (criteria != null) {
            if (criteria.getId() != null) {
                span.setAttribute("filter.used.id", true);
            }
            if (criteria.getCategory() != null) {
                // toString() do criteria filter geralmente mostra algo como [equals=Massa]
                span.setAttribute("filter.value.category", criteria.getCategory().toString());
            }
            if (criteria.getServings() != null) {
                span.setAttribute("filter.value.servings", criteria.getServings().toString());
            }
            if (criteria.getIngredients() != null) {
                // Saber se o usuário está filtrando por ingredientes (join pesado)
                span.setAttribute("filter.used.ingredients", true);
            }
        }
        // ----------------------------------------

        Specification<Recipe> specification = buildSpecification(criteria);
        Page<Recipe> result = getPaginatedRecipes(specification, pageable);
        
        // --- OpenTelemetry: Resultado ---
        span.setAttribute("context.recipe.search.total_results", result.getTotalElements());
        // --------------------------------

        return result.map(recipeMapper::toDto);
    }

    /**
     * Function to convert {@link RecipeCriteria} to a {@link Specification}
     * ...
     */
    private Specification<Recipe> buildSpecification(RecipeCriteria criteria) {
        // O buildSpecification é rápido e puramente lógico, 
        // geralmente não precisa de instrumentação própria.
        Specification<Recipe> specification = Specification.where(null);
        if (criteria != null) {
            if (criteria.getId() != null) {
                specification = specification.and(buildFilterSpecification(criteria.getId(), Recipe_.id));
            }
            if (criteria.getCategory() != null) {
                specification = specification.and(buildFilterSpecification(criteria.getCategory(), Recipe_.category));
            }
            if (criteria.getServings() != null) {
                specification = specification.and(buildFilterSpecification(criteria.getServings(), Recipe_.servings));
            }
            if (criteria.getInstructions() != null) {
                specification = specification.and(buildFilterSpecification(criteria.getInstructions(), Recipe_.instructions));
            }
            if (criteria.getIngredients() != null) {
                specification = specification.and(
                        buildSpecification(
                                criteria.getIngredients(),
                                root -> root.join(Recipe_.ingredients, JoinType.LEFT).get(Ingredient_.name)
                        )
                );
            }
        }
        return specification;
    }

    private Page<Recipe> getPaginatedRecipes(Specification<Recipe> specification, Pageable pageable) {
        // 1. Busca paginada (apenas entidades principais)
        Page<Recipe> recipePage = recipeRepository.findAll(specification, pageable);
        
        List<Long> recipeIds = recipePage.getContent().stream().map(Recipe::getId).collect(Collectors.toList());
        
        // --- OpenTelemetry: Monitoramento da Otimização ---
        // Aqui você monitora a estratégia de "fetch em dois passos"
        Span.current().setAttribute("db.fetch.ids_count", recipeIds.size());
        // --------------------------------------------------

        // 2. Busca com relacionamentos (Eager Load manual)
        List<Recipe> recipesWithIngredients = recipeRepository.findAllWithIngredientsByIds(recipeIds);

        return new PageImpl<>(recipesWithIngredients, pageable, recipePage.getTotalElements());
    }
}