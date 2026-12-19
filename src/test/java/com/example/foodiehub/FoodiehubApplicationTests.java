package com.example.foodiehub;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.util.ReflectionTestUtils;
import org.mockito.Mockito;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import com.example.foodiehub.entity.Restaurant;
import com.example.foodiehub.repository.FoodRepository;
import com.example.foodiehub.repository.RestaurantRepository;
import com.example.foodiehub.service.ChatbotService;

@SpringBootTest
class FoodiehubApplicationTests {

	@Test
	void contextLoads() {
	}

	@Test
	void chatbotOpensSouthIndianCuisineSection() {
		RestaurantRepository restaurantRepository =
				Mockito.mock(RestaurantRepository.class);
		FoodRepository foodRepository =
				Mockito.mock(FoodRepository.class);

		Restaurant southIndian = new Restaurant();
		southIndian.setId(6L);
		southIndian.setName("South Spice");
		southIndian.setCuisineType("South Indian");

		Restaurant greenBowl = new Restaurant();
		greenBowl.setId(5L);
		greenBowl.setName("The Green Bowl");
		greenBowl.setCuisineType("Healthy");

		Mockito.when(restaurantRepository.findAll())
				.thenReturn(List.of(greenBowl, southIndian));

		ChatbotService chatbotService = new ChatbotService();
		ReflectionTestUtils.setField(
				chatbotService, "restaurantRepository", restaurantRepository);
		ReflectionTestUtils.setField(
				chatbotService, "foodRepository", foodRepository);

		assertEquals(
				"/restaurants?cuisine=South%20Indian",
				chatbotService.resolveNavigation(
						"Take me to the South Indian food section"));
	}

}



