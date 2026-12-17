package com.example.werewolf.controller;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.werewolf.entity.Card;
import com.example.werewolf.entity.Game;
import com.example.werewolf.entity.GamePlayer;
import com.example.werewolf.entity.GamePlayerHand;
import com.example.werewolf.repository.CardRepository;
import com.example.werewolf.repository.GamePlayerHandRepository;
import com.example.werewolf.repository.GamePlayerRepository;
import com.example.werewolf.repository.GameRepository;
import com.example.werewolf.repository.RoleRepository;
import com.example.werewolf.service.GameStartService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.ExtendedModelMap;

@SpringBootTest
@Transactional
class PlayControllerTest {

	@Autowired
	private PlayController playController;

	@Autowired
	private GameStartService gameStartService;

	@Autowired
	private GameRepository gameRepository;

	@Autowired
	private GamePlayerRepository gamePlayerRepository;

	@Autowired
	private GamePlayerHandRepository gamePlayerHandRepository;

	@Autowired
	private CardRepository cardRepository;

	@Autowired
	private RoleRepository roleRepository;

	private GamePlayer findHuman(Long gameId) {
		return gamePlayerRepository.findByGameIdOrderBySeatOrderAsc(gameId).stream()
				.filter(p -> p.getSeatOrder() == PlayController.HUMAN_SEAT_ORDER)
				.findFirst()
				.orElseThrow();
	}

	@Test
	void プレイ画面に自分の役職名が表示される() {
		Game game = gameStartService.startGame();
		ExtendedModelMap model = new ExtendedModelMap();

		String view = playController.showPlay(game.getId(), model);

		GamePlayer human = findHuman(game.getId());
		String expectedRoleName = roleRepository.findById(human.getRoleId()).orElseThrow().getName();
		PlayerView me = (PlayerView) model.get("me");
		assertThat(view).isEqualTo("play");
		assertThat(me.getSeatOrder()).isEqualTo(PlayController.HUMAN_SEAT_ORDER);
		assertThat(me.getRoleName()).isEqualTo(expectedRoleName);
	}

	@Test
	@SuppressWarnings("unchecked")
	void 他プレイヤーの役職はModelに含まれない() {
		Game game = gameStartService.startGame();
		ExtendedModelMap model = new ExtendedModelMap();

		playController.showPlay(game.getId(), model);

		List<PlayerView> others = (List<PlayerView>) model.get("others");
		assertThat(others).hasSize(gamePlayerRepository.findByGameId(game.getId()).size() - 1);
		assertThat(others).allSatisfy(other -> {
			assertThat(other.getSeatOrder()).isNotEqualTo(PlayController.HUMAN_SEAT_ORDER);
			assertThat(other.getRoleName()).isNull();
		});
		assertThat(model.asMap().keySet()).containsExactlyInAnyOrder(
				"gameId", "currentPhase", "dayNumber", "me", "others", "hand", "gameResult", "isFinished");
	}

	@Test
	@SuppressWarnings("unchecked")
	void 手札にはin_handのカードだけが表示される() {
		Game game = gameStartService.startGame();
		GamePlayer human = findHuman(game.getId());
		Card card = cardRepository.findAll().get(0);
		gamePlayerHandRepository.save(new GamePlayerHand(human.getId(), card.getId(), "used", 1));
		gamePlayerHandRepository.save(new GamePlayerHand(human.getId(), card.getId(), "discarded", 1));
		gamePlayerHandRepository.save(new GamePlayerHand(human.getId(), card.getId(), "in_deck", 1));

		List<String> expectedNames = gamePlayerHandRepository.findByGamePlayerIdAndStatus(human.getId(), "in_hand")
				.stream()
				.map(h -> cardRepository.findById(h.getCardId()).orElseThrow().getName())
				.toList();
		ExtendedModelMap model = new ExtendedModelMap();

		playController.showPlay(game.getId(), model);

		List<HandCardView> hand = (List<HandCardView>) model.get("hand");
		assertThat(expectedNames).isNotEmpty();
		assertThat(hand).extracting(HandCardView::getName).containsExactlyInAnyOrderElementsOf(expectedNames);
	}

	@Test
	void 試合開始でプレイ画面にリダイレクトされる() {
		long before = gameRepository.count();

		String redirect = playController.startGame();

		assertThat(redirect).startsWith("redirect:/play/");
		Long gameId = Long.valueOf(redirect.substring("redirect:/play/".length()));
		assertThat(gameRepository.findById(gameId)).isPresent();
		assertThat(gameRepository.count()).isEqualTo(before + 1);
	}
}
