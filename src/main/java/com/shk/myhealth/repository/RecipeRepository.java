package com.shk.myhealth.repository;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import com.shk.myhealth.entity.Recipe;

public interface RecipeRepository extends JpaRepository<Recipe, Long>, JpaSpecificationExecutor<Recipe> {

	Optional<Recipe> findByIdAndUserId(Long id, UUID userId);

	/** With their ingredients, in the same query. */
	@EntityGraph(attributePaths = "ingredients")
	List<Recipe> findByUserIdAndIdIn(UUID userId, Collection<Long> ids);

	/** Whether some recipe of the user, hidden ones too, has that food. */
	boolean existsByUserIdAndIngredientsFoodId(UUID userId, Long foodId);

	/** The user's recipes, hidden ones too, with that name, ignoring case and accents. */
	default List<Recipe> findSameName(UUID userId, String name) {
		Specification<Recipe> ofTheUser = (root, query, cb) -> cb.equal(root.get("userId"), userId);
		return findAll(ofTheUser.and(TextSearch.same("name", name)));
	}

	/**
	 * The user's recipes. The ingredients and their foods load in batches (see {@code default_batch_fetch_size}),
	 * since a joined collection can't be paged.
	 *
	 * @param name {@code null} = any; otherwise part of the name, ignoring case and accents
	 */
	default Page<Recipe> search(UUID userId, boolean active, String name, Pageable pageable) {
		List<Specification<Recipe>> filters = new ArrayList<>();
		filters.add((root, query, cb) -> cb.equal(root.get("userId"), userId));
		filters.add((root, query, cb) -> cb.equal(root.get("active"), active));
		if (name != null) {
			filters.add(TextSearch.contains("name", name));
		}
		return findAll(Specification.allOf(filters), pageable);
	}
}
