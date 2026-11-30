package com.example.werewolf.service;

import com.example.werewolf.entity.Card;
import com.example.werewolf.entity.CardEffectType;
import com.example.werewolf.entity.CardUsageLog;
import com.example.werewolf.entity.Game;
import com.example.werewolf.entity.GamePlayer;
import com.example.werewolf.entity.Role;
import com.example.werewolf.repository.CardUsageLogRepository;
import com.example.werewolf.repository.GamePlayerRepository;
import com.example.werewolf.repository.RoleRepository;
import org.springframework.stereotype.Service;

@Service
public class CardPlayService { // カード使用用のサービス

	private final FortuneTellerService fortuneTellerService;
	private final HunterService hunterService;
	private final WerewolfService werewolfService;
	private final SuspicionService suspicionService;
	private final GamePlayerRepository gamePlayerRepository;
	private final RoleRepository roleRepository;
	private final ReportService reportService;
	private final CardUsageLogRepository cardUsageLogRepository;
	private final HandService handService;

	private static final String VILLAGER_FACTION = "村人陣営";
	private static final String WEREWOLF_FACTION = "人狼陣営";
	private static final String FORTUNE_TELLER = "占い師";

	public CardPlayService(FortuneTellerService fortuneTellerService, HunterService hunterService,
			WerewolfService werewolfService, SuspicionService suspicionService,
			GamePlayerRepository gamePlayerRepository, RoleRepository roleRepository,
			ReportService reportService, CardUsageLogRepository cardUsageLogRepository,
			HandService handService) {
		this.fortuneTellerService = fortuneTellerService;
		this.hunterService = hunterService;
		this.werewolfService = werewolfService;
		this.suspicionService = suspicionService;
		this.gamePlayerRepository = gamePlayerRepository;
		this.roleRepository = roleRepository;
		this.reportService = reportService;
		this.cardUsageLogRepository = cardUsageLogRepository;
		this.handService = handService;
	}

	// カードを使用したか、true または false　で返す
	public boolean playCard(Game game, GamePlayer actor, Card card, GamePlayer target) {
		return playCard(game, actor, card, target, null);
		// 4つで呼ばれたら、5つ目(declaredRoleId)を常にnullにして5引数版へ渡す（＝役職指定なし）
		// 騙りで役職を指定したいときは、この4引数版じゃなく5引数版を直接呼ぶ
	}

	public boolean playCard(Game game, GamePlayer actor, Card card, GamePlayer target, Long declaredRoleId) {
		return playCard(game, actor, card, target, declaredRoleId, null);
		// 5つで呼ばれたら、6つ目(declaredResult)を常にnullにして6引数版へ渡す（＝報告の中身指定なし）
	}

	// 使用したカードの効果が実際に発動したなら、そのカードを使用済みとして手札から減らす
	public boolean playCard(Game game, GamePlayer actor, Card card, GamePlayer target, Long declaredRoleId,
			String declaredResult) {
		boolean played = resolveCard(game, actor, card, target, declaredRoleId, declaredResult);
		// その使用したカードの効果が実際に発動したか、resolveCardで結果を受け取る
		
		if (played) {
			// もし、trueで成功しているなら…
			
			handService.markCardUsed(actor, card.getId());
			// そのカードをused（使用済み）として印をつけて手札から減らす
			// ※失敗なら呼ばれないので何もしない
		}
		return played;
		// カードが使えたか、trueかfalseで返す
	}

	// カードの効果を種類(effect_type)ごとに仕分けて発動する本体。使えたら true、ダメなら false
	private boolean resolveCard(Game game, GamePlayer actor, Card card, GamePlayer target, Long declaredRoleId,
			String declaredResult) {
		// null＝村側 / 役職ID＝狼側
		
		if (game == null) {
			throw new IllegalArgumentException("試合は必須");
			// もし、ゲームが空なら、エラーを出す
		}
		if (actor == null || card == null) {
			throw new IllegalArgumentException("使用者とカードは必須");
			// もし　使用者　または　カード　のどちらかが空なら
			// エラーを出す
			// ※両方空（true）ではなく、ある（false）なら通過
		}
		if (card.getEffectType() == null) {
			return false;
			// もし、カード効果の種類が空なら
			// false
		}

		// それぞれのカードを効果の種類で仕分けて、その効果を発揮させる
		// ※まだ中身を作ってない種類なので、今は false（第3歩以降で埋める）
		switch (card.getEffectType()) {
		
		// 「情報取得」のカードの場合
		case CardEffectType.INFORMATION:
			if (target == null) {
				throw new IllegalArgumentException("情報取得のカードには対象が必須");
			}
			fortuneTellerService.divineOne(game, actor, target);
			return true;
			
		// 「被疑心操作」のカードの場合
		case CardEffectType.SUSPICION:
			if (target == null) {
				throw new IllegalArgumentException("被疑心操作のカードには対象が必須");
			}
			if (card.getValue() == null) {
				throw new IllegalArgumentException("被疑心操作のカードには値が必須");
			}
			if (card.getSelfRate() != null && card.getSelfRate() > 0) {
				suspicionService.incite(game, actor, target, card.getValue(), card.getSelfRate());
				// もし、このカードの self_rate が「空じゃない」かつ「0より大きい」なら
				// 扇動カード（incite で相手＋本人の両方に記録する）
				
			} else {
				suspicionService.changeSuspicion(game, target, card.getValue());
				// もし、そうでなければ（0、または空）、相手にだけ記録する
			}
			return true;
			
		// 「宣言」のカードの場合
		case CardEffectType.DECLARATION:
			if (actor.getClaimedRoleId() != null) {
				return false;
				// 既に名乗ってたら false＝名乗りは1回だけ
			}
			Role actorRole = roleRepository.findById(actor.getRoleId())
					.orElseThrow(() -> new IllegalArgumentException("使用者の役職が存在しない"));
			if (VILLAGER_FACTION.equals(actorRole.getFaction())) {
				// もし、村人陣営と、カードを使用する人の役職の陣営が同じなら…
				
				actor.setClaimedRoleId(actor.getRoleId());
				// 名乗った役職のIDとして設定
				
			} else if (WEREWOLF_FACTION.equals(actorRole.getFaction())) {
				// そうではなく、もし人狼陣営とカードを使用する役職の陣営が同じなら…
				
				if (declaredRoleId == null) {
					throw new IllegalArgumentException("騙りには役職の指定が必須");
				}
				Role declaredRole = roleRepository.findById(declaredRoleId)
						.orElseThrow(() -> new IllegalArgumentException("指定した役職が存在しない"));
				if (!VILLAGER_FACTION.equals(declaredRole.getFaction())) {
					// もし、村人陣営と宣言した役職の陣営が同じではないのなら…
					
					throw new IllegalArgumentException("騙れるのは村側の役職のみ");
					// （村人陣営の役職しか宣言できない）
				}
				actor.setClaimedRoleId(declaredRoleId);
				// （偽の役職を）宣言した役職として設定
				
			} else {
				return false;
			}
			actor.setClaimedAtDay(game.getDayNumber());
			gamePlayerRepository.save(actor);
			// 役職を宣言した（名乗った）時に、名乗った日の日付を記録
			
			if (VILLAGER_FACTION.equals(actorRole.getFaction())) {
				reportService.backfillPastReports(game, actor);
				// もし、村人陣営なら、1日目から今日まで全部の報告をまとめて作る
			}
			
			return true;
			
		// 「報告」のカードの場合
		case CardEffectType.REPORT:
			if (actor.getClaimedRoleId() == null) {
				return false;
				// もし、名乗った役職が空＝まだ名乗ってないなら false で中止
			}
			Role reporterRole = roleRepository.findById(actor.getRoleId())
					.orElseThrow(() -> new IllegalArgumentException("使用者の役職が存在しない"));
			// 使用者の本当の役職を取ってきて、見つからなければエラー
			
			if (WEREWOLF_FACTION.equals(reporterRole.getFaction())) {
				Role claimedRole = roleRepository.findById(actor.getClaimedRoleId())
						.orElseThrow(() -> new IllegalArgumentException("名乗った役職が存在しない"));
				// もし、人狼陣営と、使用者の本当の役職の陣営が同じなら
				// 名乗った（騙った）役職を探してきて、なければエラー
				
				if (!FORTUNE_TELLER.equals(claimedRole.getName())) {
					return false;
					// もし、名乗った役職が占い師じゃないなら false で中止
				}
				boolean isDivined = "白".equals(declaredResult) || "黒".equals(declaredResult);
				// 占い（騙り）の結果が "白" または "黒" なら true、それ以外なら false
				
				if (!isDivined && !"占えなかった".equals(declaredResult)) {
					throw new IllegalArgumentException("偽報告の結果は白・黒・占えなかったのいずれか");
					// もし、占い（騙り）の結果（isDivined）がfalse（白でも黒でもない）、かつ、占えなかったでもないなら
					// エラーを出す
					// ※許されてる3つ（白/黒/占えなかった）以外の変な値が来たら弾く
				}
				if (isDivined && target == null) {
					throw new IllegalArgumentException("白・黒の偽報告には対象が必須");
					// もし、白か黒を宣言してて、かつ、占い先が空なら、
					// エラーを出す
				}
				CardUsageLog fakeLog = new CardUsageLog(game.getId(), game.getDayNumber(), "昼", actor.getId(),
						card.getId());
				// 偽の占い結果の記録を作る
				
				fakeLog.setTargetGamePlayerId(isDivined ? target.getId() : null);
				fakeLog.setDeclaredResult(declaredResult);
				// 占い（騙り）をしたか？ 白・黒なら占い先をセット、占えなかったなら占い先はなし
				// 占い（騙り）の結果(白/黒/占えなかった)をセット
				
				cardUsageLogRepository.save(fakeLog);
				return true;
				// この偽の占い結果を保存して、true（報告できた結果）を返す
			}
			if (!VILLAGER_FACTION.equals(reporterRole.getFaction())
					|| !FORTUNE_TELLER.equals(reporterRole.getName())) {
				return false;
				// 村人陣営じゃない、または占い師じゃないなら、 false で中止
				// ※通れるのは、村人陣営 かつ 占い師
			}
			return reportService.recordVillageReport(game, actor, game.getDayNumber());
			// 1日分（今日ぶん）の報告を作って、その結果(true/false)を返す

		// 「防御」のカードの場合
		case CardEffectType.DEFENSE:
			if (target == null) {
				throw new IllegalArgumentException("防御のカードには対象が必須");
			}
			hunterService.guardOne(game, actor, target);
			return true;
			
		// 「除去」のカードの場合
		case CardEffectType.REMOVAL:
			if (target == null) {
				throw new IllegalArgumentException("除去のカードには対象が必須");
			}
			werewolfService.attackOne(game, actor, target);
			return true;
		default:
			return false;
		}
	}
}
