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
public class PlayController { // ユーザーにゲームの画面を表示するための係

	static final int HUMAN_SEAT_ORDER = 1; // ゲームプレイユーザーの席
	private static final String IN_HAND = "in_hand"; // カードの置き場が「手札」であることを表す目印（statusの値）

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

	// このURLにGetでアクセスが来たら、playの画面を見せる
	@GetMapping("/play")
	public String showEntrance() {
		return "play";
	}

	// このURLにPostで指示が来たら、試合を始める処理をする
	@PostMapping("/play/start")
	public String startGame() {
		Game game = gameStartService.startGame();
		return "redirect:/play/" + game.getId();
		// 上の処理が終わったら、このURLに試合IDをくっつけて表示画面に戻す
	}

	// このURLにGetでアクセスが来たら、ユーザーに表示する用の試合画面を見せる
	@GetMapping("/play/{id}")
	public String showPlay(@PathVariable Long id, Model model) {
		// 試合を見せる係。URLからID、画面用のお盆(model)を受け取る
		
		Game game = gameRepository.findById(id)
				.orElseThrow(() -> new IllegalArgumentException("試合が見つからない: " + id));
		// その試合を探して、見つからなければエラー

		List<GamePlayer> gamePlayers = gamePlayerRepository.findByGameIdOrderBySeatOrderAsc(id);
		// ゲームIDでプレイヤー探して、席順で昇順(1→6)に並べて、gamePlayersのリストに入れる

		GamePlayer me = null;
		// ユーザーの席のための箱を用意する
		
		List<PlayerView> others = new ArrayList<>();
		// ユーザーに見せるための、他のプレイヤーを表示するリストを作る
		
		for (GamePlayer gamePlayer : gamePlayers) {
			// プレイヤーを１人ずつ取り出して
			
			if (gamePlayer.getSeatOrder() == HUMAN_SEAT_ORDER) {
				// もし、その席番号が ユーザーの席（１） なら…
				
				me = gamePlayer;
				// ユーザーの席の箱に入れる
				
			} else {
				// そうではないなら…
				
				others.add(new PlayerView(gamePlayer.getSeatOrder(), null, gamePlayer.getIsAlive()));
				// 他のプレイヤーを表示するリストに加える（席番号、役職の名前の欄は null＝空っぽ、生存状態）
				// ※自分以外のプレイヤーの役職は見せない
			}
		}
		if (me == null) {
			// もし、ユーザーの席が 空 なら…
			
			throw new IllegalStateException("人間プレイヤーの席が見つからない: 試合" + id);
			// 試合IDをつけてエラーを表示する
		}

		Long myRoleId = me.getRoleId();
		// ユーザーの役職IDを取ってくる
		
		Role myRole = roleRepository.findById(myRoleId)
				.orElseThrow(() -> new IllegalArgumentException("役職が見つからない: " + myRoleId));
		// ユーザーの役職IDから役職を探して、見つからなければエラーを表示する
		
		PlayerView myView = new PlayerView(me.getSeatOrder(), myRole.getName(), me.getIsAlive());
		// ユーザーの状態を画面に渡すための名札を作る（ユーザーの席番号、役職の名前、生存状態）

		List<HandCardView> hand = new ArrayList<>();
		// ユーザーの手札のカードを表示するためのリストを作る
		
		for (GamePlayerHand handCard : gamePlayerHandRepository.findByGamePlayerIdAndStatus(me.getId(), IN_HAND)) {
			// ユーザーのカードの記録のうち、置き場が「手札」のものを1枚ずつ取り出して
			
			Card card = cardRepository.findById(handCard.getCardId())
					.orElseThrow(() -> new IllegalArgumentException("カードが見つからない: " + handCard.getCardId()));
			// 手札の記録にはカードのIDしかないので、そのIDでカードの倉庫からカード本体を取ってくる。なければエラー
			
			hand.add(new HandCardView(card.getName(), card.getCost(), card.getTiming(), card.getEffectType()));
			// 手札のカードを画面に渡すための名札のリストに加える（カードの名前、コスト、使うタイミング、効果の種類）
		}

		GameResult gameResult = gameResultService.judge(id);
		// この試合の勝敗がついているかをjudgeで確認する
		
		boolean isFinished = gameResult != GameResult.CONTINUE;
		// 試合が終了したか、trueかfalseで結果を箱に入れる
		// 終了していたらtrue まだ続いているならfalse

		model.addAttribute("gameId", game.getId());
		model.addAttribute("currentPhase", game.getCurrentPhase());
		model.addAttribute("dayNumber", game.getDayNumber());
		model.addAttribute("me", myView);
		model.addAttribute("others", others);
		model.addAttribute("hand", hand);
		model.addAttribute("gameResult", gameResult);
		model.addAttribute("isFinished", isFinished);
		// これらの情報を画面表示用のお盆に乗せる

		return "play";
		// ユーザーに表示する用の試合画面を返す
	}
}
