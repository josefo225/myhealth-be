package com.shk.myhealth.client.usda;

import java.util.List;

import com.shk.myhealth.entity.Nutrients;
import com.shk.myhealth.entity.Portion;

/**
 * A food of the USDA that has all the values the app needs.
 *
 * @param per100   for 100 g: the USDA never uses milliliters
 * @param portions empty in the results of a search
 */
public record UsdaFood(Long fdcId, String name, String collection, Nutrients per100, List<Portion> portions) {
}
