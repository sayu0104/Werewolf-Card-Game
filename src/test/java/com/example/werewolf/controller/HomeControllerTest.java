package com.example.werewolf.controller;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class HomeControllerTest {

	@Autowired
	private HomeController homeController;

	@Test
	void トップページのテンプレートが返る() {
		String view = homeController.home();

		assertThat(view).isEqualTo("home");
	}
}
