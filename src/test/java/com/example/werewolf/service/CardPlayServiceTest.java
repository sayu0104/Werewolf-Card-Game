package com.example.werewolf.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.werewolf.entity.Card;
import com.example.werewolf.entity.CardEffectType;
import com.example.werewolf.entity.CardUsageLog;
import com.example.werewolf.entity.Game;
import com.example.werewolf.entity.GamePlayer;
import com.example.werewolf.entity.GamePlayerHand;
import com.example.werewolf.entity.NightAction;
import com.example.werewolf.entity.RoleGuaranteedCard;
import com.example.werewolf.entity.SuspicionPoint;
import com.example.werewolf.repository.CardRepository;
import com.example.werewolf.repository.CardUsageLogRepository;
import com.example.werewolf.repository.GamePlayerHandRepository;
import com.example.werewolf.repository.GamePlayerRepository;
import com.example.werewolf.repository.NightActionRepository;
import com.example.werewolf.repository.RoleGuaranteedCardRepository;
import com.example.werewolf.repository.RoleRepository;
import com.example.werewolf.repository.SuspicionPointRepository;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class CardPlayServiceTest {

	@Autowired
	private CardPlayService cardPlayService;

	@Autowired
	private GameStartService gameStartService;

	@Autowired
	private GamePlayerRepository gamePlayerRepository;

	@Autowired
	private RoleRepository roleRepository;

	@Autowired
	private NightActionRepository nightActionRepository;

	@Autowired
	private SuspicionPointRepository suspicionPointRepository;

	@Autowired
	private CardRepository cardRepository;

	@Autowired
	private CardUsageLogRepository cardUsageLogRepository;

	@Autowired
	private ReportService reportService;

	@Autowired
	private HandService handService;

	@Autowired
	private GamePlayerHandRepository gamePlayerHandRepository;

	@Autowired
	private RoleGuaranteedCardRepository roleGuaranteedCardRepository;

	@Test
	void 情報取得のカードで人狼を占うと黒の記録が作られる() {
		Game game = gameStartService.startGame();
		GamePlayer actor = findByRoleName(game, "占い師");
		GamePlayer target = findByRoleName(game, "人狼");
		Card card = new Card("占いカード", CardEffectType.INFORMATION, "昼", 1);
		// 占いをする人として占い師の役職、占われる人として人狼の役職、そして占いのカードを用意する

		boolean handled = cardPlayService.playCard(game, actor, card, target);
		// 占いカードを使う。使えたか（true/false）が handled に入る

		assertThat(handled).isTrue();
		// 占いカードはちゃんと使えたはず（true）
		
		NightAction nightAction = findOnlyDivination(game);
		// このゲームの夜の行動の記録を取ってくる
		
		assertThat(nightAction.getActorGamePlayerId()).isEqualTo(actor.getId());
		assertThat(nightAction.getTargetGamePlayerId()).isEqualTo(target.getId());
		assertThat(nightAction.getIsWerewolf()).isTrue();
		// 行動した人のIDは同じなはず（占い師）
		// ターゲットになった人のIDは同じなはず（人狼）
		// その人狼の記録は、true（人狼である・黒）という結果になっているはず
	}

	@Test
	void 情報取得のカードで村人を占うと白の記録が作られる() {
		Game game = gameStartService.startGame();
		GamePlayer actor = findByRoleName(game, "占い師");
		GamePlayer target = findByRoleName(game, "村人");
		Card card = new Card("占いカード", CardEffectType.INFORMATION, "昼", 1);
		// 占いをする人として占い師の役職、占われる人として村人の役職、そして占いのカードを用意する

		boolean handled = cardPlayService.playCard(game, actor, card, target);
		// 占いカードを使う。使えたか（true/false）が handled に入る

		assertThat(handled).isTrue();
		// 占いカードはちゃんと使えたはず（true）
		
		NightAction nightAction = findOnlyDivination(game);
		// このゲームの夜の行動の記録を取ってくる
		
		assertThat(nightAction.getTargetGamePlayerId()).isEqualTo(target.getId());
		assertThat(nightAction.getIsWerewolf()).isFalse();
		// ターゲットになった人のIDは同じなはず（村人）
		// その村人の記録は、false（人狼ではない・白）という結果になっているはず
	}

	@Test
	void 防御のカードを使うと護衛の記録が作られる() {
		Game game = gameStartService.startGame();
		GamePlayer actor = findByRoleName(game, "狩人");
		GamePlayer target = findByRoleName(game, "村人");
		Card card = new Card("護衛カード", CardEffectType.DEFENSE, "夜", 1);
		// 護衛する人として狩人、護衛される人として村人、そして護衛のカードを用意する

		boolean handled = cardPlayService.playCard(game, actor, card, target);
		// カードを使用して護衛を実行、その結果をカードが使えた(true)か・使えなかった(false)か

		assertThat(handled).isTrue();
		// 護衛カードは使えた（true）なはず

		List<NightAction> nightActions = nightActionRepository.findByGameIdAndActionType(game.getId(), "護衛");
		// 護衛の記録を用意する
		
		assertThat(nightActions).hasSize(1);
		// 記録は１件あるはず
		
		NightAction nightAction = nightActions.get(0);
		// 記録の１件目を取ってくる
		
		assertThat(nightAction.getGameId()).isEqualTo(game.getId());
		assertThat(nightAction.getDayNumber()).isEqualTo(game.getDayNumber());
		assertThat(nightAction.getActorGamePlayerId()).isEqualTo(actor.getId());
		assertThat(nightAction.getTargetGamePlayerId()).isEqualTo(target.getId());
		// ゲームのIDは同じなはず
		// 日付は同じなはず
		// 護衛を行った人のIDは同じなはず
		// 護衛をされた人のIDは同じなはず
	}

	@Test
	void 除去のカードを使うと襲撃の記録が作られる() {
		Game game = gameStartService.startGame();
		GamePlayer actor = findByRoleName(game, "人狼");
		GamePlayer target = findByRoleName(game, "村人");
		Card card = new Card("襲撃カード", CardEffectType.REMOVAL, "夜", 1);
		// 襲撃する人として人狼、襲撃される人として村人、そして襲撃のカードを用意する

		boolean handled = cardPlayService.playCard(game, actor, card, target);
		// カードを使用して襲撃を実行、その結果をカードが使えた(true)か・使えなかった(false)か

		assertThat(handled).isTrue();
		// 襲撃カードは使えた（true）なはず

		List<NightAction> nightActions = nightActionRepository.findByGameIdAndActionType(game.getId(), "襲撃");
		// 襲撃の記録を用意する
		
		assertThat(nightActions).hasSize(1);
		// 記録は１件あるはず
		
		NightAction nightAction = nightActions.get(0);
		// 記録の１件目を取ってくる
		
		assertThat(nightAction.getGameId()).isEqualTo(game.getId());
		assertThat(nightAction.getDayNumber()).isEqualTo(game.getDayNumber());
		assertThat(nightAction.getActorGamePlayerId()).isEqualTo(actor.getId());
		assertThat(nightAction.getTargetGamePlayerId()).isEqualTo(target.getId());
		// ゲームのIDは同じなはず
		// 日付は同じなはず
		// 襲撃を行った人のIDは同じなはず
		// 襲撃をされた人のIDは同じなはず
	}

	@Test
	void 疑うカードを使うと対象の被疑心が正の値で記録される() {
		Game game = gameStartService.startGame();
		GamePlayer actor = findByRoleName(game, "占い師");
		GamePlayer target = findByRoleName(game, "村人");
		Card card = new Card("疑う（弱）", CardEffectType.SUSPICION, "昼", 1);
		card.setValue(3);
		// 疑いをかける人として占い師、疑いをかけられる人として村人、
		// そして疑う（弱）カードを、疑心ポイント＋３として用意する

		boolean handled = cardPlayService.playCard(game, actor, card, target);
		// カードを使用して、その結果をカードが使えた(true)か・使えなかった(false)か

		assertThat(handled).isTrue();
		// 疑う（弱）カードは使えた（true）なはず
		
		List<SuspicionPoint> points = suspicionPointRepository.findByGameIdAndGamePlayerId(game.getId(),
				target.getId());
		// 疑いをかけられたプレイヤー（村人）の疑心ポイントの記録を取ってくる
		
		assertThat(points).hasSize(1);
		assertThat(points.get(0).getPointsDelta()).isEqualTo(3);
		assertThat(points.get(0).getGameId()).isEqualTo(game.getId());
		assertThat(points.get(0).getGamePlayerId()).isEqualTo(target.getId());
		assertThat(points.get(0).getDayNumber()).isEqualTo(game.getDayNumber());
		// その記録は１件なはず
		// 疑心ポイントは３ポイント動いたはず
		// ゲームのIDは同じなはず
		// その記録のプレイヤーIDは、疑われたプレイヤー（村人）と同じなはず
		// その記録の日付と、今のゲームの日付は同じなはず
	}

	@Test
	void 扇動カードを使うと対象と自分の被疑心が両方上がる() {
		Game game = gameStartService.startGame();
		GamePlayer actor = findByRoleName(game, "狂人");
		GamePlayer target = findByRoleName(game, "村人");
		Card card = new Card("扇動", CardEffectType.SUSPICION, "昼", 1);
		card.setValue(10);
		card.setSelfRate(0.3);
		// カードを使う人として狂人、使われる対象として村人
		// 扇動カードを疑心ポイント+10与えるものとして用意する

		boolean handled = cardPlayService.playCard(game, actor, card, target);
		// カードを使用して、その結果をカードが使えた(true)か・使えなかった(false)か

		assertThat(handled).isTrue();
		// 扇動カードは使えた（true）なはず

		List<SuspicionPoint> targetPoints = suspicionPointRepository.findByGameIdAndGamePlayerId(game.getId(),
				target.getId());
		List<SuspicionPoint> actorPoints = suspicionPointRepository.findByGameIdAndGamePlayerId(game.getId(),
				actor.getId());
		// カードを使った人（狂人）と、使われた人（村人）の疑心ポイントの記録を取ってくる

		assertThat(targetPoints).hasSize(1);
		assertThat(targetPoints.get(0).getPointsDelta()).isEqualTo(10);
		assertThat(targetPoints.get(0).getGamePlayerId()).isEqualTo(target.getId());
		assertThat(actorPoints).hasSize(1);
		assertThat(actorPoints.get(0).getPointsDelta()).isEqualTo(3);
		assertThat(actorPoints.get(0).getGamePlayerId()).isEqualTo(actor.getId());
		// そのカードを使われた人の記録は１件なはず
		// 疑心ポイントは+10動いたはず
		// その記録のプレイヤーIDは、カードを使われたプレイヤー（村人）と同じなはず
		// そのカードを使った人の記録は１件なはず
		// 疑心ポイントは+3動いたはず（扇動カードで疑いをかけた分の30%が本人に入るため）
		// その記録のプレイヤーIDは、カードを使ったプレイヤー（狂人）と同じなはず
	}

	@Test
	void 擁護カードを使うと対象の被疑心が負の値で記録される() {
		Game game = gameStartService.startGame();
		GamePlayer actor = findByRoleName(game, "占い師");
		GamePlayer target = findByRoleName(game, "村人");
		Card card = new Card("擁護（弱）", CardEffectType.SUSPICION, "昼", 1);
		card.setValue(-3);
		// 疑いを擁護する人として占い師、擁護される人として村人、
		// そして擁護（弱）カードを、疑心ポイント－３として用意する

		boolean handled = cardPlayService.playCard(game, actor, card, target);
		// カードを使用して、その結果をカードが使えた(true)か・使えなかった(false)か

		assertThat(handled).isTrue();
		// 擁護（弱）カードは使えた（true）なはず
		
		List<SuspicionPoint> points = suspicionPointRepository.findByGameIdAndGamePlayerId(game.getId(),
				target.getId());
		// 擁護をされたプレイヤー（村人）の疑心ポイントの記録を取ってくる
		
		assertThat(points).hasSize(1);
		assertThat(points.get(0).getPointsDelta()).isEqualTo(-3);
		// その記録は１件なはず
		// 疑心ポイントは－３ポイント動いたはず
	}

	@Test
	void 未対応のeffect_typeでも落ちずにfalseを返す() {
		Game game = gameStartService.startGame();
		GamePlayer actor = findByRoleName(game, "占い師");
		GamePlayer target = findByRoleName(game, "村人");
		Card card = new Card("なぞカード", "存在しない効果", "昼", 1);
		// 実行する人として占い師、その対象先として村人、なぞカード（未対応の種類）を用意する

		boolean handled = cardPlayService.playCard(game, actor, card, target);
		// カードを使用して、その結果をカードが使えた(true)か・使えなかった(false)か

		assertThat(handled).isFalse();
		assertThat(nightActionRepository.findByGameIdAndActionType(game.getId(), "占い")).isEmpty();
		assertThat(nightActionRepository.findByGameIdAndActionType(game.getId(), "護衛")).isEmpty();
		assertThat(nightActionRepository.findByGameIdAndActionType(game.getId(), "襲撃")).isEmpty();
		// カードは使用できなかったはず（false）
		// 夜の行動記録として、占いは記録されていないはず
		// 夜の行動記録として、護衛は記録されていないはず
		// 夜の行動記録として、襲撃は記録されていないはず
	}

	@Test
	void 名乗りカードで占い師が名乗ると自分の役職と現在日が記録される() {
		Game game = gameStartService.startGame();
		GamePlayer actor = findByRoleName(game, "占い師");
		Card card = new Card("名乗りカード", CardEffectType.DECLARATION, "昼", 1);
		// 実行する人として占い師、名乗りカードを用意する

		boolean handled = cardPlayService.playCard(game, actor, card, null);
		// カードを使用して、その結果をカードが使えた(true)か・使えなかった(false)か

		assertThat(handled).isTrue();
		GamePlayer saved = gamePlayerRepository.findById(actor.getId()).orElseThrow();
		assertThat(saved.getClaimedRoleId()).isEqualTo(actor.getRoleId());
		assertThat(saved.getClaimedAtDay()).isEqualTo(game.getDayNumber());
		// カードは使用できたはず（true）
		// ゲームプレイヤーの倉庫に、実行した人（占い師）のIDを取ってくる
		// その保存した記録にある名乗った役職IDと、実行した人（占い師）の役職IDは同じはず
		// その保存した記録にある名乗った日の日付と、今のゲーム日付は同じはず
	}

	@Test
	void 名乗りカードで狩人が名乗ると自分の役職と現在日が記録される() {
		Game game = gameStartService.startGame();
		GamePlayer actor = findByRoleName(game, "狩人");
		Card card = new Card("名乗りカード", CardEffectType.DECLARATION, "昼", 1);
		// 実行する人として狩人、名乗りカードを用意する

		boolean handled = cardPlayService.playCard(game, actor, card, null);
		// カードを使用して、その結果をカードが使えた(true)か・使えなかった(false)か

		assertThat(handled).isTrue();
		GamePlayer saved = gamePlayerRepository.findById(actor.getId()).orElseThrow();
		assertThat(saved.getClaimedRoleId()).isEqualTo(actor.getRoleId());
		assertThat(saved.getClaimedAtDay()).isEqualTo(game.getDayNumber());
		// カードは使用できたはず（true）
		// ゲームプレイヤーの倉庫に、実行した人（狩人）のIDを取ってくる
		// その保存した記録にある名乗った役職IDと、実行した人（狩人）の役職IDは同じはず
		// その保存した記録にある名乗った日の日付と、今のゲーム日付は同じはず
	}

	@Test
	void 名乗り済みの2回目の名乗りはfalseで内容は変わらない() {
		Game game = gameStartService.startGame();
		GamePlayer actor = findByRoleName(game, "占い師");
		Card card = new Card("名乗りカード", CardEffectType.DECLARATION, "昼", 1);
		cardPlayService.playCard(game, actor, card, null);
		Integer firstDay = actor.getClaimedAtDay();
		game.setDayNumber(game.getDayNumber() + 1);
		// 実行をする人として占い師、名乗りカードを用意をして、実行する
		// 初日の記録として、名乗った日の日付を取ってくる
		// ゲーム内の日付を1日進める

		boolean handled = cardPlayService.playCard(game, actor, card, null);
		// カードを使用して、その結果をカードが使えた(true)か・使えなかった(false)か

		assertThat(handled).isFalse();
		GamePlayer saved = gamePlayerRepository.findById(actor.getId()).orElseThrow();
		assertThat(saved.getClaimedRoleId()).isEqualTo(actor.getRoleId());
		assertThat(saved.getClaimedAtDay()).isEqualTo(firstDay);
		// カードは使用できなかったはず（false） ※名乗りカードは1人につき1回しか使用できないため
		// ゲームプレイヤーの倉庫に、実行した人（占い師）のIDを取ってくる
		// その保存した記録にある名乗った役職IDと、実行した人（占い師）の役職IDは同じはず
		// その保存した記録にある名乗った日の日付と、ゲーム初日の日付は同じはず
	}

	@Test
	void 人狼が騙りで占い師を名乗ると指定役職と現在日が記録される() {
		Game game = gameStartService.startGame();
		GamePlayer actor = findByRoleName(game, "人狼");
		Long fortuneTellerId = roleRepository.findByName("占い師").orElseThrow().getId();
		Card card = new Card("名乗りカード", CardEffectType.DECLARATION, "昼", 1);
		// 実行する人として人狼と、占い師の役職ID、名乗りのカードを用意する

		boolean handled = cardPlayService.playCard(game, actor, card, null, fortuneTellerId);
		// カードを使用して、その結果をカードが使えた(true)か・使えなかった(false)か
		// ※名乗る役職は占い師の役職

		assertThat(handled).isTrue();
		GamePlayer saved = gamePlayerRepository.findById(actor.getId()).orElseThrow();
		assertThat(saved.getClaimedRoleId()).isEqualTo(fortuneTellerId);
		assertThat(saved.getClaimedAtDay()).isEqualTo(game.getDayNumber());
		// カードは使用できたはず（true）
		// ゲームプレイヤーの倉庫に、実行した人（人狼）のIDを取ってくる
		// その保存した記録にある名乗った役職IDと、占い師の役職IDは同じはず
		// その保存した記録にある名乗った日の日付と、今のゲーム日付は同じはず
	}

	@Test
	void 狂人も騙りで占い師を名乗れる() {
		Game game = gameStartService.startGame();
		GamePlayer actor = findByRoleName(game, "狂人");
		Long fortuneTellerId = roleRepository.findByName("占い師").orElseThrow().getId();
		Card card = new Card("名乗りカード", CardEffectType.DECLARATION, "昼", 1);
		// 実行する人として狂人を用意する
		// 名乗る役職として、占い師の役職IDを取ってくる
		// 名乗りカードを用意する

		boolean handled = cardPlayService.playCard(game, actor, card, null, fortuneTellerId);
		// カードを使用して、その結果をカードが使えた(true)か・使えなかった(false)か
		// ※名乗る役職は占い師の役職

		assertThat(handled).isTrue();
		GamePlayer saved = gamePlayerRepository.findById(actor.getId()).orElseThrow();
		assertThat(saved.getClaimedRoleId()).isEqualTo(fortuneTellerId);
		assertThat(saved.getClaimedAtDay()).isEqualTo(game.getDayNumber());
		// カードは使用できたはず（true）
		// ゲームプレイヤーの倉庫に、実行した人（狂人）のIDを取ってくる
		// その保存した記録にある名乗った役職IDと、占い師の役職IDは同じはず
		// その保存した記録にある名乗った日の日付と、今のゲーム日付は同じはず
	}

	@Test
	void 人狼側の役職を騙ろうとするとエラーになり記録されない() {
		Game game = gameStartService.startGame();
		GamePlayer actor = findByRoleName(game, "人狼");
		Card card = new Card("名乗りカード", CardEffectType.DECLARATION, "昼", 1);
		// 実行する人として人狼と、名乗りカードを用意する

		for (String roleName : List.of("人狼", "狂人")) {
			Long wolfSideId = roleRepository.findByName(roleName).orElseThrow().getId();
			// 人狼陣営の役職（人狼、狂人）を1つずつ取り出して…
			// それぞれ役職の名前から、役職のIDを探して、用意する
			
			assertThatThrownBy(() -> cardPlayService.playCard(game, actor, card, null, wolfSideId))
					.isInstanceOf(IllegalArgumentException.class);
			// その役職ID（人狼陣営の役職）で名乗るカードを使用すると、エラー（IllegalArgumentException）が出るはず
		}
		assertThat(actor.getClaimedRoleId()).isNull();
		// 実行した人（人狼）の、名乗った役職IDは空である
	}

	@Test
	void 存在しない役職を騙ろうとするとエラーになる() {
		Game game = gameStartService.startGame();
		GamePlayer actor = findByRoleName(game, "人狼");
		Card card = new Card("名乗りカード", CardEffectType.DECLARATION, "昼", 1);
		// 実行する人として人狼と、名乗りカードを用意する

		assertThatThrownBy(() -> cardPlayService.playCard(game, actor, card, null, -1L))
				.isInstanceOf(IllegalArgumentException.class);
		// カードを使用して、エラー（IllegalArgumentException）が出るはず
		// ※存在しない役職IDを指定しているため
	}

	@Test
	void 役職指定なしで人狼が宣言するとエラーになる() {
		Game game = gameStartService.startGame();
		GamePlayer actor = findByRoleName(game, "人狼");
		Card card = new Card("名乗りカード", CardEffectType.DECLARATION, "昼", 1);
		// 実行する人として人狼と、名乗りカードを用意する

		assertThatThrownBy(() -> cardPlayService.playCard(game, actor, card, null))
				.isInstanceOf(IllegalArgumentException.class);
		// カードを使用して、エラー（IllegalArgumentException）が出るはず
		// ※人狼は役職を指定しなければ名乗れないため
		
		assertThat(actor.getClaimedRoleId()).isNull();
		// 実行した人（人狼）の、名乗った役職IDは空である
	}

	@Test
	void 騙り済みの2回目はfalseで内容は変わらない() {
		Game game = gameStartService.startGame();
		GamePlayer actor = findByRoleName(game, "人狼");
		Long fortuneTellerId = roleRepository.findByName("占い師").orElseThrow().getId();
		Long hunterId = roleRepository.findByName("狩人").orElseThrow().getId();
		Card card = new Card("名乗りカード", CardEffectType.DECLARATION, "昼", 1);
		cardPlayService.playCard(game, actor, card, null, fortuneTellerId);
		// 実行する人として人狼と、名乗る役職として占い師の役職IDと、狩人の役職ID、名乗りカードを用意する
		// 名乗る役職を占い師として、名乗りカードを使用する

		boolean handled = cardPlayService.playCard(game, actor, card, null, hunterId);
		// カードを使用して、その結果をカードが使えた(true)か・使えなかった(false)か
		// ※今回名乗るのは狩人の役職

		assertThat(handled).isFalse();
		GamePlayer saved = gamePlayerRepository.findById(actor.getId()).orElseThrow();
		assertThat(saved.getClaimedRoleId()).isEqualTo(fortuneTellerId);
		// カードは使用できなかったはず（false）
		// ゲームプレイヤーの倉庫に、実行した人（人狼）のIDを保存する
		// その保存した記録にある名乗った役職IDと、占い師の役職IDは同じはず
		// ※始めに名乗った役職は占い師で、名乗りは1回のみのため
	}

	@Test
	void 占い師が人狼を占った後に結果報告すると黒が記録される() {
		Game game = gameStartService.startGame();
		GamePlayer actor = findByRoleName(game, "占い師");
		GamePlayer target = findByRoleName(game, "人狼");
		Card divine = new Card("占いカード", CardEffectType.INFORMATION, "昼", 1);
		Card report = findRealCard("結果報告");
		cardPlayService.playCard(game, actor, divine, target);
		cardPlayService.playCard(game, actor, new Card("名乗りカード", CardEffectType.DECLARATION, "昼", 1), null);

		boolean handled = cardPlayService.playCard(game, actor, report, null);

		assertThat(handled).isTrue();
		List<CardUsageLog> logs = cardUsageLogRepository.findByGameId(game.getId());
		assertThat(logs).hasSize(1);
		assertThat(logs.get(0).getDeclaredResult()).isEqualTo("黒");
		assertThat(logs.get(0).getTargetGamePlayerId()).isEqualTo(target.getId());
		assertThat(logs.get(0).getGamePlayerId()).isEqualTo(actor.getId());
		assertThat(logs.get(0).getCardId()).isEqualTo(report.getId());
		assertThat(logs.get(0).getPhase()).isEqualTo("昼");
		assertThat(logs.get(0).getDayNumber()).isEqualTo(game.getDayNumber());
	}

	@Test
	void 占い師が村人を占った後に結果報告すると白が記録される() {
		Game game = gameStartService.startGame();
		GamePlayer actor = findByRoleName(game, "占い師");
		GamePlayer target = findByRoleName(game, "村人");
		Card divine = new Card("占いカード", CardEffectType.INFORMATION, "昼", 1);
		Card report = findRealCard("結果報告");
		cardPlayService.playCard(game, actor, divine, target);
		cardPlayService.playCard(game, actor, new Card("名乗りカード", CardEffectType.DECLARATION, "昼", 1), null);

		boolean handled = cardPlayService.playCard(game, actor, report, null);

		assertThat(handled).isTrue();
		List<CardUsageLog> logs = cardUsageLogRepository.findByGameId(game.getId());
		assertThat(logs).hasSize(1);
		assertThat(logs.get(0).getDeclaredResult()).isEqualTo("白");
		assertThat(logs.get(0).getTargetGamePlayerId()).isEqualTo(target.getId());
	}

	@Test
	void 名乗っていない占い師が結果報告するとfalseで記録されない() {
		Game game = gameStartService.startGame();
		GamePlayer actor = findByRoleName(game, "占い師");
		GamePlayer target = findByRoleName(game, "人狼");
		Card divine = new Card("占いカード", CardEffectType.INFORMATION, "昼", 1);
		Card report = findRealCard("結果報告");
		cardPlayService.playCard(game, actor, divine, target);

		boolean handled = cardPlayService.playCard(game, actor, report, null);

		assertThat(handled).isFalse();
		assertThat(cardUsageLogRepository.findByGameId(game.getId())).isEmpty();
	}

	@Test
	void その日に占っていない占い師が結果報告するとfalseで記録されない() {
		Game game = gameStartService.startGame();
		GamePlayer actor = findByRoleName(game, "占い師");
		Card report = findRealCard("結果報告");
		cardPlayService.playCard(game, actor, new Card("名乗りカード", CardEffectType.DECLARATION, "昼", 1), null);

		boolean handled = cardPlayService.playCard(game, actor, report, null);

		assertThat(handled).isFalse();
		assertThat(cardUsageLogRepository.findByGameId(game.getId())).isEmpty();
	}

	@Test
	void 占い師が過去に占った日ぶんは名乗ると遡って報告が記録される() {
		Game game = gameStartService.startGame();
		GamePlayer actor = findByRoleName(game, "占い師");
		GamePlayer wolf = findByRoleName(game, "人狼");
		GamePlayer villager = findByRoleName(game, "村人");
		Card divine = new Card("占いカード", CardEffectType.INFORMATION, "昼", 1);
		game.setDayNumber(1);
		cardPlayService.playCard(game, actor, divine, wolf);
		game.setDayNumber(2);
		cardPlayService.playCard(game, actor, divine, villager);
		game.setDayNumber(3);

		boolean handled = cardPlayService.playCard(game, actor, new Card("名乗りカード", CardEffectType.DECLARATION, "昼", 1),
				null);

		assertThat(handled).isTrue();
		List<CardUsageLog> logs = cardUsageLogRepository.findByGameId(game.getId());
		assertThat(logs).hasSize(2);
		CardUsageLog day1 = logs.stream().filter(log -> log.getDayNumber() == 1).findFirst().orElseThrow();
		CardUsageLog day2 = logs.stream().filter(log -> log.getDayNumber() == 2).findFirst().orElseThrow();
		assertThat(day1.getDeclaredResult()).isEqualTo("黒");
		assertThat(day1.getTargetGamePlayerId()).isEqualTo(wolf.getId());
		assertThat(day2.getDeclaredResult()).isEqualTo("白");
		assertThat(day2.getTargetGamePlayerId()).isEqualTo(villager.getId());
		assertThat(day1.getCardId()).isEqualTo(findRealCard("結果報告").getId());
		assertThat(day1.getPhase()).isEqualTo("昼");
	}

	@Test
	void 占っていない日は遡り報告がスキップされる() {
		Game game = gameStartService.startGame();
		GamePlayer actor = findByRoleName(game, "占い師");
		GamePlayer wolf = findByRoleName(game, "人狼");
		game.setDayNumber(2);
		cardPlayService.playCard(game, actor, new Card("占いカード", CardEffectType.INFORMATION, "昼", 1), wolf);
		game.setDayNumber(3);

		cardPlayService.playCard(game, actor, new Card("名乗りカード", CardEffectType.DECLARATION, "昼", 1), null);

		List<CardUsageLog> logs = cardUsageLogRepository.findByGameId(game.getId());
		assertThat(logs).hasSize(1);
		assertThat(logs.get(0).getDayNumber()).isEqualTo(2);
	}

	@Test
	void 報告済みの日は遡り報告で二重に記録されない() {
		Game game = gameStartService.startGame();
		GamePlayer actor = findByRoleName(game, "占い師");
		GamePlayer wolf = findByRoleName(game, "人狼");
		game.setDayNumber(1);
		cardPlayService.playCard(game, actor, new Card("占いカード", CardEffectType.INFORMATION, "昼", 1), wolf);
		cardPlayService.playCard(game, actor, new Card("名乗りカード", CardEffectType.DECLARATION, "昼", 1), null);
		game.setDayNumber(3);

		reportService.backfillPastReports(game, actor);
		reportService.backfillPastReports(game, actor);

		assertThat(cardUsageLogRepository.findByGameId(game.getId())).hasSize(1);
	}

	@Test
	void 狩人が名乗っても遡り報告は作られない() {
		Game game = gameStartService.startGame();
		GamePlayer actor = findByRoleName(game, "狩人");
		game.setDayNumber(3);

		cardPlayService.playCard(game, actor, new Card("名乗りカード", CardEffectType.DECLARATION, "昼", 1), null);

		assertThat(cardUsageLogRepository.findByGameId(game.getId())).isEmpty();
	}

	private GamePlayer claimAs(Game game, String actorRoleName, String claimedRoleName) {
		GamePlayer actor = findByRoleName(game, actorRoleName);
		Long claimedId = roleRepository.findByName(claimedRoleName).orElseThrow().getId();
		cardPlayService.playCard(game, actor, new Card("名乗りカード", CardEffectType.DECLARATION, "昼", 1), null,
				claimedId);
		return actor;
	}

	@Test
	void 人狼が占い師を騙って偽報告で黒を宣言すると記録される() {
		Game game = gameStartService.startGame();
		GamePlayer actor = claimAs(game, "人狼", "占い師");
		GamePlayer target = findByRoleName(game, "村人");
		Card report = findRealCard("偽報告");

		boolean handled = cardPlayService.playCard(game, actor, report, target, null, "黒");

		assertThat(handled).isTrue();
		List<CardUsageLog> logs = cardUsageLogRepository.findByGameId(game.getId());
		assertThat(logs).hasSize(1);
		assertThat(logs.get(0).getDeclaredResult()).isEqualTo("黒");
		assertThat(logs.get(0).getTargetGamePlayerId()).isEqualTo(target.getId());
		assertThat(logs.get(0).getGamePlayerId()).isEqualTo(actor.getId());
		assertThat(logs.get(0).getCardId()).isEqualTo(report.getId());
		assertThat(logs.get(0).getPhase()).isEqualTo("昼");
		assertThat(logs.get(0).getDayNumber()).isEqualTo(game.getDayNumber());
	}

	@Test
	void 狂人も占い師を騙って偽報告できる() {
		Game game = gameStartService.startGame();
		GamePlayer actor = claimAs(game, "狂人", "占い師");
		GamePlayer target = findByRoleName(game, "村人");

		boolean handled = cardPlayService.playCard(game, actor, findRealCard("偽報告"), target, null, "白");

		assertThat(handled).isTrue();
		List<CardUsageLog> logs = cardUsageLogRepository.findByGameId(game.getId());
		assertThat(logs).hasSize(1);
		assertThat(logs.get(0).getDeclaredResult()).isEqualTo("白");
		assertThat(logs.get(0).getTargetGamePlayerId()).isEqualTo(target.getId());
	}

	@Test
	void 占えなかったを選ぶと対象なしで記録される() {
		Game game = gameStartService.startGame();
		GamePlayer actor = claimAs(game, "人狼", "占い師");

		boolean handled = cardPlayService.playCard(game, actor, findRealCard("偽報告"), null, null, "占えなかった");

		assertThat(handled).isTrue();
		List<CardUsageLog> logs = cardUsageLogRepository.findByGameId(game.getId());
		assertThat(logs).hasSize(1);
		assertThat(logs.get(0).getDeclaredResult()).isEqualTo("占えなかった");
		assertThat(logs.get(0).getTargetGamePlayerId()).isNull();
	}

	@Test
	void 白黒の偽報告で対象がnullだとエラーになり記録されない() {
		Game game = gameStartService.startGame();
		GamePlayer actor = claimAs(game, "人狼", "占い師");
		Card report = findRealCard("偽報告");

		assertThatThrownBy(() -> cardPlayService.playCard(game, actor, report, null, null, "白"))
				.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> cardPlayService.playCard(game, actor, report, null, null, "黒"))
				.isInstanceOf(IllegalArgumentException.class);
		assertThat(cardUsageLogRepository.findByGameId(game.getId())).isEmpty();
	}

	@Test
	void 白黒占えなかった以外の偽報告はエラーになり記録されない() {
		Game game = gameStartService.startGame();
		GamePlayer actor = claimAs(game, "人狼", "占い師");
		GamePlayer target = findByRoleName(game, "村人");
		Card report = findRealCard("偽報告");

		assertThatThrownBy(() -> cardPlayService.playCard(game, actor, report, target, null, "灰"))
				.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> cardPlayService.playCard(game, actor, report, target, null, null))
				.isInstanceOf(IllegalArgumentException.class);
		assertThat(cardUsageLogRepository.findByGameId(game.getId())).isEmpty();
	}

	@Test
	void 名乗っていない人狼の偽報告はfalseで記録されない() {
		Game game = gameStartService.startGame();
		GamePlayer actor = findByRoleName(game, "人狼");
		GamePlayer target = findByRoleName(game, "村人");

		boolean handled = cardPlayService.playCard(game, actor, findRealCard("偽報告"), target, null, "黒");

		assertThat(handled).isFalse();
		assertThat(cardUsageLogRepository.findByGameId(game.getId())).isEmpty();
	}

	@Test
	void 狩人を騙った人狼の偽報告はfalseで記録されない() {
		Game game = gameStartService.startGame();
		GamePlayer actor = claimAs(game, "人狼", "狩人");
		GamePlayer target = findByRoleName(game, "村人");

		boolean handled = cardPlayService.playCard(game, actor, findRealCard("偽報告"), target, null, "黒");

		assertThat(handled).isFalse();
		assertThat(cardUsageLogRepository.findByGameId(game.getId())).isEmpty();
	}

	private Card findRealCard(String name) {
		return cardRepository.findAll().stream()
				.filter(card -> name.equals(card.getName()))
				.findFirst()
				.orElseThrow();
	}

	private List<GamePlayerHand> handsOf(GamePlayer player, Card card, String status) {
		return gamePlayerHandRepository.findByGamePlayerIdAndStatus(player.getId(), status).stream()
				.filter(hand -> hand.getCardId().equals(card.getId()))
				.toList();
	}

	private GamePlayerHand randomSlotHand(GamePlayer player) {
		List<Long> guaranteed = roleGuaranteedCardRepository.findByRoleId(player.getRoleId()).stream()
				.map(RoleGuaranteedCard::getCardId)
				.toList();
		return gamePlayerHandRepository.findByGamePlayerIdAndStatus(player.getId(), "in_hand").stream()
				.filter(hand -> !guaranteed.contains(hand.getCardId()))
				.findFirst()
				.orElseThrow();
	}

	@Test
	void カードを使うと手札のその行がin_handからusedになる() {
		Game game = gameStartService.startGame();
		GamePlayer actor = findByRoleName(game, "占い師");
		Card declare = cardRepository.findFirstByName("名乗り").orElseThrow();

		boolean handled = cardPlayService.playCard(game, actor, declare, null);

		assertThat(handled).isTrue();
		assertThat(handsOf(actor, declare, "in_hand")).isEmpty();
		assertThat(handsOf(actor, declare, "used")).hasSize(1);
	}

	@Test
	void 同じカードを複数持っていても使うのは1枚だけ() {
		Game game = gameStartService.startGame();
		GamePlayer actor = findByRoleName(game, "占い師");
		GamePlayer target = findByRoleName(game, "村人");
		GamePlayerHand hand = randomSlotHand(actor);
		Card card = cardRepository.findById(hand.getCardId()).orElseThrow();
		gamePlayerHandRepository.save(new GamePlayerHand(actor.getId(), card.getId(), "in_hand", 1));
		int inHandBefore = handsOf(actor, card, "in_hand").size();

		boolean handled = cardPlayService.playCard(game, actor, card, target);

		assertThat(handled).isTrue();
		assertThat(handsOf(actor, card, "used")).hasSize(1);
		assertThat(handsOf(actor, card, "in_hand")).hasSize(inHandBefore - 1);
	}

	@Test
	void 使ったランダムカードは次ターンの入れ替えで捨て札になる() {
		Game game = gameStartService.startGame();
		GamePlayer actor = findByRoleName(game, "占い師");
		GamePlayer target = findByRoleName(game, "村人");
		GamePlayerHand hand = randomSlotHand(actor);
		Card card = cardRepository.findById(hand.getCardId()).orElseThrow();
		cardPlayService.playCard(game, actor, card, target);
		game.setDayNumber(2);

		handService.drawRandomCards(game);

		assertThat(gamePlayerHandRepository.findById(hand.getId()).orElseThrow().getStatus()).isEqualTo("discarded");
	}

	@Test
	void 成功しなかった使用ではusedにならない() {
		Game game = gameStartService.startGame();
		GamePlayer actor = findByRoleName(game, "占い師");
		Card declare = cardRepository.findFirstByName("名乗り").orElseThrow();
		cardPlayService.playCard(game, actor, declare, null);
		gamePlayerHandRepository.save(new GamePlayerHand(actor.getId(), declare.getId(), "in_hand", 1));

		boolean handled = cardPlayService.playCard(game, actor, declare, null);

		assertThat(handled).isFalse();
		assertThat(handsOf(actor, declare, "in_hand")).hasSize(1);
		assertThat(handsOf(actor, declare, "used")).hasSize(1);
	}

	@Test
	void 保証枠を使った後も次ターンに手札へ用意される() {
		Game game = gameStartService.startGame();
		GamePlayer actor = findByRoleName(game, "占い師");
		Card declare = cardRepository.findFirstByName("名乗り").orElseThrow();
		cardPlayService.playCard(game, actor, declare, null);
		game.setDayNumber(2);

		handService.drawRandomCards(game);
		handService.dealGuaranteedCards(game);

		assertThat(handsOf(actor, declare, "in_hand")).hasSize(1);
	}

	// 役職の名前で絞って探す
	private GamePlayer findByRoleName(Game game, String roleName) {
		return gamePlayerRepository.findByGameId(game.getId()).stream()
				.filter(player -> roleName.equals(roleRepository.findById(player.getRoleId()).orElseThrow().getName()))
				.findFirst()
				.orElseThrow();
	}

	// 夜の行動の記録の占い結果が１件あることを確認して、その記録を取ってくる
	private NightAction findOnlyDivination(Game game) {
		List<NightAction> nightActions = nightActionRepository.findByGameIdAndActionType(game.getId(), "占い");
		assertThat(nightActions).hasSize(1);
		return nightActions.get(0);
	}
}
