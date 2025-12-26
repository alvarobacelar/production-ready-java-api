package com.parolaraul.recipeapi.service.impl;

import com.parolaraul.recipeapi.domain.Ingredient;
import com.parolaraul.recipeapi.repository.IngredientRepository;
import com.parolaraul.recipeapi.service.IngredientService;
import com.parolaraul.recipeapi.service.dto.IngredientDTO;
import com.parolaraul.recipeapi.service.mapper.IngredientMapper;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import io.opentelemetry.api.trace.Span;

import java.util.Optional;

@Service
@Transactional
public class IngredientServiceImpl implements IngredientService {

    private final Logger log = LoggerFactory.getLogger(IngredientServiceImpl.class);
    private final IngredientRepository ingredientRepository;
    private final IngredientMapper ingredientMapper;

    // 1. Injeção do Registry do Micrometer
    private final MeterRegistry meterRegistry;

    public IngredientServiceImpl(IngredientRepository ingredientRepository,
                                 IngredientMapper ingredientMapper,
                                 MeterRegistry meterRegistry) {
        this.ingredientRepository = ingredientRepository;
        this.ingredientMapper = ingredientMapper;
        this.meterRegistry = meterRegistry;
    }

    @Override
    public IngredientDTO save(IngredientDTO ingredientDTO) {
        log.debug("Request to save Ingredient : {}", ingredientDTO);

        // --- OpenTelemetry (Contexto do Trace) ---
        Span.current().setAttribute("context.ingredient.action", "save");
        // ... (seus atributos de span existentes)

        try {
            Ingredient ingredient = ingredientMapper.toEntity(ingredientDTO);
            ingredient = ingredientRepository.save(ingredient);

            Span.current().setAttribute("context.ingredient.generated_id", ingredient.getId());
            Span.current().setAttribute("context.ingredient.name", ingredientDTO.name());

            // 2. Custom Metric: Contador de Sucesso
            // Nome: ingredient.operations | Tags: type=create, status=success
            meterRegistry.counter("ingredient.operations", "type", "create", "status", "success").increment();

            return ingredientMapper.toDto(ingredient);

        } catch (Exception e) {
            // 3. Custom Metric: Contador de Erro
            // Isso permite criar alertas se a taxa de erro subir
            meterRegistry.counter("ingredient.operations", "type", "create", "status", "error").increment();

            // É boa prática registrar o erro no Span também
            Span.current().recordException(e);
            throw e;
        }
    }

    @Override
    public IngredientDTO update(IngredientDTO ingredientDTO) {
        log.debug("Request to update Ingredient : {}", ingredientDTO);

        Span.current().setAttribute("context.ingredient.action", "update");
        // ...

        try {
            Ingredient ingredient = ingredientMapper.toEntity(ingredientDTO);
            ingredient = ingredientRepository.save(ingredient);

            // Custom Metric
            meterRegistry.counter("ingredient.operations", "type", "update", "status", "success").increment();

            return ingredientMapper.toDto(ingredient);
        } catch (Exception e) {
            meterRegistry.counter("ingredient.operations", "type", "update", "status", "error").increment();
            throw e;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Page<IngredientDTO> findAll(Pageable pageable) {
        log.debug("Request to get all Ingredients");

        Span.current().setAttribute("context.ingredient.action", "find_all");

        // 4. Custom Metric: Timer
        // Diferente do Span (que mede latência individual), o Timer cria histogramas agregados.
        // Útil para SLAs (ex: "99% das buscas devem ser < 500ms")
        return Timer.builder("ingredient.search.time")
                .description("Tempo de execução da busca de ingredientes")
                .tag("page.size", String.valueOf(pageable.getPageSize())) // Tag interessante para performance
                .register(meterRegistry)
                .record(() -> {
                    // Executa a lógica dentro do timer
                    return ingredientRepository.findAll(pageable).map(ingredientMapper::toDto);
                });
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<IngredientDTO> findOne(Long id) {
        // ... lógica existente ...
        // Counters de leitura (Get) geralmente são menos úteis que timers,
        // a menos que você queira medir "Cache Hit/Miss" (se tivesse cache).
        return ingredientRepository.findById(id).map(ingredientMapper::toDto);
    }

    @Override
    public void delete(Long id) {
        log.debug("Request to delete Ingredient : {}", id);

        Span.current().setAttribute("context.ingredient.action", "delete");

        try {
            ingredientRepository.deleteById(id);
            // Custom Metric
            meterRegistry.counter("ingredient.operations", "type", "delete", "status", "success").increment();
        } catch (Exception e) {
            meterRegistry.counter("ingredient.operations", "type", "delete", "status", "error").increment();
            throw e;
        }
    }
}