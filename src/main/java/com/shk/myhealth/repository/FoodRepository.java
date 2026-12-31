package com.shk.myhealth.repository;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import com.shk.myhealth.entity.Food;

public interface FoodRepository extends JpaRepository<Food, Long>, JpaSpecificationExecutor<Food> {

	Optional<Food> findByIdAndUserId(Long id, UUID userId);

	Optional<Food> findByUserIdAndFdcId(UUID userId, Long fdcId);

	List<Food> findByUserIdAndIdIn(UUID userId, Collection<Long> ids);

	List<Food> findByUserIdAndFdcIdIn(UUID userId, Collection<Long> fdcIds);

	/** The user's foods, hidden ones too, with that name, ignoring case and accents. */
	default List<Food> findSameName(UUID userId, String name) {
		Specification<Food> ofTheUser = (root, query, cb) -> cb.equal(root.get("userId"), userId);
		return findAll(ofTheUser.and(TextSearch.same("name", name)));
	}

	/**
	 * The user's foods. A Specification (instead of a JPQL {@code @Query}) keeps unknown sort
	 * properties a 400.
	 *
	 * @param name {@code null} = any; otherwise part of the name, ignoring case and accents
	 */
	default Page<Food> search(UUID userId, boolean active, String name, Pageable pageable) {
		List<Specification<Food>> filters = new ArrayList<>();
		filters.add((root, query, cb) -> cb.equal(root.get("userId"), userId));
		filters.add((root, query, cb) -> cb.equal(root.get("active"), active));
		if (name != null) {
			filters.add(TextSearch.contains("name", name));
		}
		return findAll(Specification.allOf(filters), pageable);
	}
}
