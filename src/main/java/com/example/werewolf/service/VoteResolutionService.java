package com.example.werewolf.service;

import com.example.werewolf.entity.Game;
import com.example.werewolf.entity.Vote;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class VoteResolutionService {

	private final VotingService votingService;
	private final VoteCountService voteCountService;
	private final ExecutionService executionService;

	public VoteResolutionService(VotingService votingService, VoteCountService voteCountService,
			ExecutionService executionService) {
		this.votingService = votingService;
		this.voteCountService = voteCountService;
		this.executionService = executionService;
	}

	public ExecutionResult resolveRunoff(Game game, List<Long> tiedPlayerIds) {
		if (tiedPlayerIds.size() < 2) {
			return ExecutionResult.NO_EXECUTION;
		}

		List<Vote> runoffVotes = votingService.runoff(game, tiedPlayerIds);
		ExecutionResult result = executionService.execute(voteCountService.findMostVoted(runoffVotes));
		if (result == ExecutionResult.NEEDS_REVOTE) {
			return ExecutionResult.NO_EXECUTION;
		}
		return result;
	}
}
