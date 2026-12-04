package com.example.werewolf.service;

import com.example.werewolf.entity.Game;
import com.example.werewolf.entity.GamePlayer;
import com.example.werewolf.entity.Vote;
import com.example.werewolf.repository.GamePlayerRepository;
import com.example.werewolf.repository.VoteRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.springframework.stereotype.Service;

@Service
public class VotingService { // 投票ロジック（投票先の選び方は今はランダム。後で差し替え予定）

	private final GamePlayerRepository gamePlayerRepository;
	private final VoteRepository voteRepository;

	public VotingService(GamePlayerRepository gamePlayerRepository, VoteRepository voteRepository) {
		this.gamePlayerRepository = gamePlayerRepository;
		this.voteRepository = voteRepository;
		// 必要な係（倉庫）を受け取って、VotingServiceに入れる
	}

	public List<Vote> vote(Game game) {
		// 1つのゲームを渡して投票メソッドを実行
		
		List<GamePlayer> alivePlayers = new ArrayList<>();
		// 生存しているプレイヤーだけが入る、新しいリストを作る
		
		for (GamePlayer gamePlayer : gamePlayerRepository.findByGameId(game.getId())) {
			// その試合の全プレイヤーを、1人ずつ、gamePlayer（1人用の箱）に取り出して
			
			if (gamePlayer.getIsAlive()) {
				// もし生きていたら
				
				alivePlayers.add(gamePlayer);
				// alivePlayers に足す（死んでる人は足さない＝スルー）
			}
		}

		List<Vote> votes = new ArrayList<>();
		// 全員の投票結果をまとめる新しいリストを作る
		
		for (GamePlayer voter : alivePlayers) {
			// 生存プレイヤーを1人ずつ、voter（投票する人）に取り出す
			
			GamePlayer target = chooseTarget(alivePlayers, voter);
			// 生存プレイヤーと投票する側を使って、ターゲットを選ばせるメソッドで、ターゲットの箱に入れる
			
			Vote vote = new Vote(game.getId(), game.getDayNumber(), voter.getId(), target.getId());
			// 必要なもの（ゲームID・日付・投票する人ID・される人ID）を使って、新たに投票をする。その状態を箱に入れる
			
			votes.add(voteRepository.save(vote));
			// その1人分の投票を、倉庫にセーブして、まとめるリストに追加
		}
		
		return votes;
		// 生存プレイヤー全員分繰り返す
	}

	// 決選投票：候補者だけに絞って、生存者全員に投票し直させる
	public List<Vote> runoff(Game game, List<Long> candidateIds) {
		if (candidateIds == null || candidateIds.size() < 2) {
			// もし、候補者がいない または 候補者が2人未満 なら…
			
			throw new IllegalArgumentException("決選投票の候補は2人以上必要");
			// エラーを出す
		}

		List<GamePlayer> alivePlayers = new ArrayList<>();
		// 生存しているプレイヤーを集めるリストの箱を作る
		
		List<GamePlayer> candidates = new ArrayList<>();
		// 投票の候補者になるプレイヤーを集めるリストの箱を作る
		
		for (GamePlayer gamePlayer : gamePlayerRepository.findByGameId(game.getId())) {
			// その試合のプレイヤーを1人ずつ取り出して
			
			if (gamePlayer.getIsAlive()) {
				// もし、そのプレイヤーが生存しているなら…
				
				alivePlayers.add(gamePlayer);
				// 生存しているプレイヤーのリストに加える
				
				if (candidateIds.contains(gamePlayer.getId())) {
					// もし、この生存プレイヤーのIDが候補リスト(candidateIds)に入っている（＝この人は候補者）なら
					
					candidates.add(gamePlayer);
					// 投票の候補者リストに加える
				}
			}
		}
		if (candidates.size() < 2) {
			// もし、投票の候補者リストが2人未満なら…
			
			throw new IllegalArgumentException("決選投票の候補に生存者が2人未満");
			// エラーを出す
		}

		List<Vote> votes = new ArrayList<>();
		// 投票結果をまとめるためのリストを作る
		
		for (GamePlayer voter : alivePlayers) {
			// 生存しているプレイヤーの中から、投票する人を1人ずつ取り出して
			
			GamePlayer target = chooseTarget(candidates, voter);
			// 候補者の中から投票先を1人選ぶ（決選なので候補だけが対象・自分は除外）
			
			Vote vote = new Vote(game.getId(), game.getDayNumber(), voter.getId(), target.getId());
			// 投票を実行する
			
			vote.setRound(2);
			// この票を round=2（決選投票＝2回戦目）として記録する
			
			votes.add(voteRepository.save(vote));
			// 投票の結果を保存する
		}
		return votes;
		// 投票の結果を返す
	}

	private GamePlayer chooseTarget(List<GamePlayer> alivePlayers, GamePlayer voter) {
		// 投票先を選ぶ（今はランダム。将来は「賢い判断」に差し替える）
		// 自分以外を候補にして、ランダムに1人選んで返す
		
		List<GamePlayer> candidates = new ArrayList<>();
		for (GamePlayer player : alivePlayers) {
			if (!player.getId().equals(voter.getId())) {
				// もし player が voter と別人なら（＝自分自身でなければ）
				
				candidates.add(player);
				// 候補に足す（自分は候補に入れない）
			}
		}
		if (candidates.isEmpty()) { // もし候補が空なら（自分1人だけの保険）
			candidates = alivePlayers; // しかたなく、自分含む全員を候補にする
		}

		int index = new Random().nextInt(candidates.size()); // ランダムな番号を1個出す（0〜候補数-1）
		return candidates.get(index); // その番号の候補を返す
	}
}
