package com.example.werewolf.controller;

import com.example.werewolf.entity.Card;
import com.example.werewolf.entity.Game;
import com.example.werewolf.entity.GamePlayer;
import com.example.werewolf.entity.GamePlayerHand;
import com.example.werewolf.entity.Role;
import com.example.werewolf.repository.CardRepository;
import com.example.werewolf.repository.GamePlayerHandRepository;
import com.example.werewolf.repository.GamePlayerRepository;
import com.example.werewolf.repository.GameRepository;
import com.example.werewolf.repository.RoleRepository;
import com.example.werewolf.service.GameResult;
import com.example.werewolf.service.GameResultService;
import com.example.werewolf.service.GameStartService;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;

@Controller
public class PlayController {

	static final int HUMAN_SEAT_ORDER = 1;
	private static final String IN_HAND = "in_hand";

	private final GameStartService gameStartService;
	private final GameRepository gameRepository;
	private final GamePlayerRepository gamePlayerRepository;
	private final GamePlayerHandRepository gamePlayerHandRepository;
	private final CardRepository cardRepository;
	private final RoleRepository roleRepository;
	private final GameResultService gameResultService;

	public PlayController(GameStartService gameStartService, GameRepository gameRepository,
			GamePlayerRepository gamePlayerRepository, GamePlayerHandRepository gamePlayerHandRepository,
			CardRepository cardRepository, RoleRepository roleRepository, GameResultService gameResultService) {
		this.gameStartService = gameStartService;
		this.gameRepository = gameRepository;
		this.gamePlayerRepository = gamePlayerRepository;
		this.gamePlayerHandRepository = gamePlayerHandRepository;
		this.cardRepository = cardRepository;
		this.roleRepository = roleRepository;
		this.gameResultService = gameResultService;
	}

	@GetMapping("/play")
	public String showEntrance() {
		return "play";
	}

	@PostMapping("/play/start")
	public String startGame() {
		Game game = gameStartService.startGame();
		return "redirect:/play/" + game.getId();
	}

	@GetMapping("/play/{id}")
	public String showPlay(@PathVariable Long id, Model model) {
		Game game = gameRepository.findById(id)
				.orElseThrow(() -> new IllegalArgumentException("試合が見つからない: " + id));

		List<GamePlayer> gamePlayers = gamePlayerRepository.findByGameIdOrderBySeatOrderAsc(id);

		GamePlayer me = null;
		List<PlayerView> others = new ArrayList<>();
		for (GamePlayer gamePlayer : gamePlayers) {
			if (gamePlayer.getSeatOrder() == HUMAN_SEAT_ORDER) {
				me = gamePlayer;
			} else {
				others.add(new PlayerView(gamePlayer.getSeatOrder(), null, gamePlayer.getIsAlive()));
			}
		}
		if (me == null) {
			throw new IllegalStateException("人間プレイヤーの席が見つからない: 試合" + id);
		}

		Long myRoleId = me.getRoleId();
		Role myRole = roleRepository.findById(myRoleId)
				.orElseThrow(() -> new IllegalArgumentException("役職が見つからない: " + myRoleId));
		PlayerView myView = new PlayerView(me.getSeatOrder(), myRole.getName(), me.getIsAlive());

		List<HandCardView> hand = new ArrayList<>();
		for (GamePlayerHand handCard : gamePlayerHandRepository.findByGamePlayerIdAndStatus(me.getId(), IN_HAND)) {
			Card card = cardRepository.findById(handCard.getCardId())
					.orElseThrow(() -> new IllegalArgumentException("カードが見つからない: " + handCard.getCardId()));
			hand.add(new HandCardView(card.getName(), card.getCost(), card.getTiming(), card.getEffectType()));
		}

		GameResult gameResult = gameResultService.judge(id);
		boolean isFinished = gameResult != GameResult.CONTINUE;

		model.addAttribute("gameId", game.getId());
		model.addAttribute("currentPhase", game.getCurrentPhase());
		model.addAttribute("dayNumber", game.getDayNumber());
		model.addAttribute("me", myView);
		model.addAttribute("others", others);
		model.addAttribute("hand", hand);
		model.addAttribute("gameResult", gameResult);
		model.addAttribute("isFinished", isFinished);

		return "play";
	}
}
