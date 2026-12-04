package com.example.werewolf.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.example.werewolf.entity.Game;
import com.example.werewolf.entity.GamePlayer;
import com.example.werewolf.entity.Vote;
import com.example.werewolf.repository.GamePlayerRepository;
import com.example.werewolf.repository.VoteRepository;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class VoteResolutionServiceTest {

	@Autowired
	private VotingService votingService;

	@Autowired
	private VoteCountService voteCountService;

	@Autowired
	private ExecutionService executionService;

	@Autowired
	private GameStartService gameStartService;

	@Autowired
	private GamePlayerRepository gamePlayerRepository;

	@Autowired
	private VoteRepository voteRepository;

	private Vote vote(Game game, int round, Long voterId, Long targetId) {
		Vote vote = new Vote(game.getId(), game.getDayNumber(), voterId, targetId);
		vote.setRound(round);
		return vote;
	}

	@Test
	void 決選投票はround2で候補の中だけに投票される() {
		Game game = gameStartService.startGame();
		List<GamePlayer> players = gamePlayerRepository.findByGameId(game.getId());
		List<Long> candidates = List.of(players.get(0).getId(), players.get(1).getId());

		List<Vote> votes = votingService.runoff(game, candidates);

		assertThat(votes).hasSize(players.size());
		assertThat(votes).allSatisfy(vote -> {
			assertThat(vote.getRound()).isEqualTo(2);
			assertThat(candidates).contains(vote.getTargetGamePlayerId());
			assertThat(vote.getTargetGamePlayerId()).isNotEqualTo(vote.getVoterGamePlayerId());
		});
	}

	@Test
	void 候補が2人未満の決選投票は例外() {
		Game game = gameStartService.startGame();
		Long id = gamePlayerRepository.findByGameId(game.getId()).get(0).getId();

		assertThatThrownBy(() -> votingService.runoff(game, List.of(id))).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void 決選投票で1人に決まれば処刑される() {
		Game game = gameStartService.startGame();
		List<GamePlayer> players = gamePlayerRepository.findByGameId(game.getId());
		Long a = players.get(0).getId();
		Long b = players.get(1).getId();
		Long c = players.get(2).getId();

		VotingService mockVoting = mock(VotingService.class);
		when(mockVoting.runoff(any(), any()))
				.thenReturn(List.of(vote(game, 2, c, a), vote(game, 2, b, a), vote(game, 2, a, b)));
		VoteResolutionService service = new VoteResolutionService(mockVoting, voteCountService, executionService);

		ExecutionResult result = service.resolveRunoff(game, List.of(a, b));

		assertThat(result).isEqualTo(ExecutionResult.EXECUTED);
		assertThat(gamePlayerRepository.findById(a).orElseThrow().getIsAlive()).isFalse();
		assertThat(gamePlayerRepository.findById(b).orElseThrow().getIsAlive()).isTrue();
	}

	@Test
	void 決選投票でも同数なら処刑なし() {
		Game game = gameStartService.startGame();
		List<GamePlayer> players = gamePlayerRepository.findByGameId(game.getId());
		Long a = players.get(0).getId();
		Long b = players.get(1).getId();
		Long c = players.get(2).getId();

		VotingService mockVoting = mock(VotingService.class);
		when(mockVoting.runoff(any(), any())).thenReturn(List.of(vote(game, 2, c, a), vote(game, 2, a, b)));
		VoteResolutionService service = new VoteResolutionService(mockVoting, voteCountService, executionService);

		ExecutionResult result = service.resolveRunoff(game, List.of(a, b));

		assertThat(result).isEqualTo(ExecutionResult.NO_EXECUTION);
		assertThat(gamePlayerRepository.findById(a).orElseThrow().getIsAlive()).isTrue();
		assertThat(gamePlayerRepository.findById(b).orElseThrow().getIsAlive()).isTrue();
	}

	@Test
	void 実サービスで決選投票を通すと処刑か処刑なしのどちらかになる() {
		Game game = gameStartService.startGame();
		List<GamePlayer> players = gamePlayerRepository.findByGameId(game.getId());
		List<Long> tied = List.of(players.get(0).getId(), players.get(1).getId());
		VoteResolutionService service = new VoteResolutionService(votingService, voteCountService, executionService);

		ExecutionResult result = service.resolveRunoff(game, tied);

		assertThat(result).isIn(ExecutionResult.EXECUTED, ExecutionResult.NO_EXECUTION);
		assertThat(voteRepository.countByGameIdAndDayNumber(game.getId(), game.getDayNumber()))
				.isEqualTo(players.size());
	}
}
