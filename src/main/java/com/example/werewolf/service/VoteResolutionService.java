package com.example.werewolf.service;

import com.example.werewolf.entity.Game;
import com.example.werewolf.entity.Vote;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class VoteResolutionService { // 決選投票

	private final VotingService votingService;
	private final VoteCountService voteCountService;
	private final ExecutionService executionService;

	public VoteResolutionService(VotingService votingService, VoteCountService voteCountService,
			ExecutionService executionService) {
		this.votingService = votingService;
		this.voteCountService = voteCountService;
		this.executionService = executionService;
	}

	// 投票の結果が同数の場合、再投票をする（再投票は1回まで）
	public ExecutionResult resolveRunoff(Game game, List<Long> tiedPlayerIds) {
		if (tiedPlayerIds.size() < 2) {
			// もし、最多票数のプレイヤーが2人未満なら…
			
			return ExecutionResult.NO_EXECUTION;
			// 処刑はなし
		}

		List<Vote> runoffVotes = votingService.runoff(game, tiedPlayerIds);
		// 候補者を最多票数同数のプレイヤーのみに絞って再投票をさせ、その票を runoffVotes に入れる
		
		ExecutionResult result = executionService.execute(voteCountService.findMostVoted(runoffVotes));
		// その票を集計して最多得票のプレイヤーを出し、処刑判定にかけて結果を result に入れる
		
		if (result == ExecutionResult.NEEDS_REVOTE) {
			// もし、再投票の結果、まだ同数になるようなら…
			
			return ExecutionResult.NO_EXECUTION;
			// その日は処刑はなし（再投票は1回まで）
		}
		return result;
		// その日の処刑判定の結果を返す
	}
}
