package com.parolaraul.recipeapi.service.impl;

import com.parolaraul.recipeapi.domain.Recipe;
import com.parolaraul.recipeapi.repository.RecipeRepository;
import com.parolaraul.recipeapi.service.RecipeService;
import com.parolaraul.recipeapi.service.dto.RecipeDTO;
import com.parolaraul.recipeapi.service.mapper.RecipeMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.opentelemetry.api.trace.Span;

import java.util.Optional;

/**
 * Service Implementation for managing {@link Recipe}.
 */
@Service
@Transactional
public class RecipeServiceImpl implements RecipeService {

    private final Logger log = LoggerFactory.getLogger(RecipeServiceImpl.class);

    private final RecipeRepository recipeRepository;

    private final RecipeMapper recipeMapper;

    public RecipeServiceImpl(RecipeRepository recipeRepository, RecipeMapper recipeMapper) {
        this.recipeRepository = recipeRepository;
        this.recipeMapper = recipeMapper;
    }

    @Override
    public RecipeDTO save(RecipeDTO recipeDTO) {
        log.debug("Request to save Recipe : {}", recipeDTO);
        
        // --- OpenTelemetry: Criação ---
        Span span = Span.current();
        span.setAttribute("context.recipe.action", "create"); // Diferencio 'create' de 'save' genérico

        if (recipeDTO.category() != null) {
            span.setAttribute("context.recipe.category", recipeDTO.category());
        }
        if (recipeDTO.category() != null) {
            span.setAttribute("context.recipe.servings", recipeDTO.servings());
        }
        // ------------------------------

        Recipe recipe = recipeMapper.toEntity(recipeDTO);
        recipe = recipeRepository.save(recipe);
        
        // Captura o ID gerado pelo banco
        span.setAttribute("context.recipe.id", recipe.getId());
        
        return recipeMapper.toDto(recipe);
    }

    @Override
    public RecipeDTO update(RecipeDTO recipeDTO) {
        log.debug("Request to update Recipe : {}", recipeDTO);
        
        // --- OpenTelemetry: Atualização ---
        Span span = Span.current();
        span.setAttribute("context.recipe.action", "update");
        span.setAttribute("context.recipe.id", recipeDTO.id());
        
        // Útil para ver se estão mudando a categoria de uma receita existente
        if (recipeDTO.category() != null) {
            span.setAttribute("context.recipe.category", recipeDTO.category());
        }
        // ----------------------------------

        Recipe recipe = recipeMapper.toEntity(recipeDTO);
        recipe = recipeRepository.save(recipe);
        return recipeMapper.toDto(recipe);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<RecipeDTO> findOne(Long id) {
        log.debug("Request to get Recipe : {}", id);
        
        // --- OpenTelemetry: Leitura ---
        Span.current().setAttribute("context.recipe.action", "find_one");
        Span.current().setAttribute("context.recipe.id", id);
        // ------------------------------

        return recipeRepository.findById(id).map(recipe -> {
            // Opcional: Marcar no trace que o registro foi encontrado
            Span.current().setAttribute("context.recipe.found", true);
            return recipeMapper.toDto(recipe);
        });
    }

    @Override
    public void delete(Long id) {
        log.debug("Request to delete Recipe : {}", id);
        
        // --- OpenTelemetry: Remoção ---
        Span.current().setAttribute("context.recipe.action", "delete");
        Span.current().setAttribute("context.recipe.id", id);
        // ------------------------------

        recipeRepository.deleteById(id);
    }
}