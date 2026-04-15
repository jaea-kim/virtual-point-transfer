package com.virtualpointtransfer.service.transfer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.SliceImpl;
import org.springframework.data.domain.Sort;

import com.virtualpointtransfer.common.ApiException;
import com.virtualpointtransfer.common.ErrorCode;
import com.virtualpointtransfer.domain.transfer.Transfer;
import com.virtualpointtransfer.domain.transfer.TransferRequest;
import com.virtualpointtransfer.domain.transfer.TransferRequestStatus;
import com.virtualpointtransfer.domain.user.User;
import com.virtualpointtransfer.domain.wallet.PointWallet;
import com.virtualpointtransfer.dto.transfer.TransferHistoryResponse;
import com.virtualpointtransfer.repository.transfer.TransferRepository;
import com.virtualpointtransfer.repository.transfer.TransferRequestRepository;
import com.virtualpointtransfer.repository.user.UserRepository;

@ExtendWith(MockitoExtension.class)
class TransferServiceTest {

    @Mock
    private TransferRequestRepository transferRequestRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private TransferRepository transferRepository;

    @Mock
    private TransferExecutionService transferExecutionService;

    @Mock
    private TransferPostProcessService transferPostProcessService;

    private TransferService transferService;

    @BeforeEach
    void setUp() {
        transferService = new TransferService(
                transferRequestRepository,
                transferRepository,
                userRepository,
                transferExecutionService,
                transferPostProcessService
        );
    }

    @Test
    void createsProcessingTransferRequestWhenNoExistingRequestExists() {
        User sender = userReference(1L);
        User receiver = userReference(2L);

        when(userRepository.getReferenceById(1L)).thenReturn(sender);
        when(userRepository.getReferenceById(2L)).thenReturn(receiver);
        when(transferRequestRepository.save(any(TransferRequest.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        TransferRequest createdRequest = transferService.createNewRequest(1L, 2L, 1000L, "idem-key");

        assertThat(createdRequest.getStatus()).isEqualTo(TransferRequestStatus.PROCESSING);
        assertThat(createdRequest.getUser().getId()).isEqualTo(1L);
        assertThat(createdRequest.getReceiverUser().getId()).isEqualTo(2L);
        assertThat(createdRequest.getAmount()).isEqualTo(1000L);
        assertThat(createdRequest.getIdempotencyKey()).isEqualTo("idem-key");

        ArgumentCaptor<TransferRequest> transferRequestCaptor = ArgumentCaptor.forClass(TransferRequest.class);
        verify(transferRequestRepository).save(transferRequestCaptor.capture());
        assertThat(transferRequestCaptor.getValue().getCreatedAt()).isNotNull();
        assertThat(transferRequestCaptor.getValue().getUpdatedAt()).isNotNull();
    }

    @Test
    void findsExistingRequestByUserIdAndIdempotencyKey() {
        TransferRequest existingRequest = transferRequest(10L, 1L, 2L, 1000L, "idem-key",
                TransferRequestStatus.COMPLETED);

        when(transferRequestRepository.findByUserIdAndIdempotencyKey(1L, "idem-key"))
                .thenReturn(Optional.of(existingRequest));

        Optional<TransferRequest> foundRequest = transferService.findTransferRequest(1L, "idem-key");

        assertThat(foundRequest).containsSame(existingRequest);
    }

    @Test
    void detectsPayloadMismatchUsingReceiverIdAndAmount() {
        TransferRequest existingRequest = transferRequest(13L, 1L, 2L, 1000L, "idem-key",
                TransferRequestStatus.COMPLETED);

        boolean payloadMismatch = transferService.isPayloadMismatch(existingRequest, 3L, 2000L);

        assertThat(payloadMismatch).isTrue();
        assertThat(transferService.isPayloadMismatch(existingRequest, 2L, 1000L)).isFalse();
    }

    @Test
    void executesTransferBodyWhenNewRequestIsCreated() {
        User sender = userReference(1L);
        User receiver = userReference(2L);
        TransferExecution execution = new TransferExecution(
                20L,
                2L,
                1000L,
                LocalDateTime.of(2026, 4, 13, 12, 0),
                9000L
        );

        when(userRepository.existsById(2L)).thenReturn(true);
        when(transferRequestRepository.findByUserIdAndIdempotencyKey(1L, "idem-key")).thenReturn(Optional.empty());
        when(userRepository.getReferenceById(1L)).thenReturn(sender);
        when(userRepository.getReferenceById(2L)).thenReturn(receiver);
        when(transferRequestRepository.save(any(TransferRequest.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(transferExecutionService.execute(any(TransferRequest.class))).thenReturn(execution);

        TransferResult result = transferService.transfer(1L, 2L, 1000L, "idem-key");

        assertThat(result.resultType()).isEqualTo(TransferResultType.CREATED);
        assertThat(result.transferId()).isEqualTo(20L);
        assertThat(result.balanceAfter()).isEqualTo(9000L);
        verify(transferExecutionService).execute(any(TransferRequest.class));
        verify(transferPostProcessService).complete(any(TransferRequest.class));
    }

    @Test
    void rejectsSelfTransferAfterTransferRequestLookupWhenNoExistingRequestExists() {
        when(transferRequestRepository.findByUserIdAndIdempotencyKey(1L, "idem-key")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> transferService.transfer(1L, 1L, 1000L, "idem-key"))
                .isInstanceOf(ApiException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.SELF_TRANSFER_NOT_ALLOWED);

        verify(transferRequestRepository).findByUserIdAndIdempotencyKey(1L, "idem-key");
        verify(transferExecutionService, never()).execute(any());
        verify(transferPostProcessService, never()).fail(any(), any());
    }

    @Test
    void rejectsUnknownReceiverAfterTransferRequestLookupWhenNoExistingRequestExists() {
        when(userRepository.existsById(2L)).thenReturn(false);
        when(transferRequestRepository.findByUserIdAndIdempotencyKey(1L, "idem-key")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> transferService.transfer(1L, 2L, 1000L, "idem-key"))
                .isInstanceOf(ApiException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.RECEIVER_NOT_FOUND);

        verify(transferRequestRepository).findByUserIdAndIdempotencyKey(1L, "idem-key");
        verify(transferExecutionService, never()).execute(any());
        verify(transferPostProcessService, never()).fail(any(), any());
    }

    @Test
    void checksPayloadMismatchBeforeParticipantValidationWhenRequestAlreadyExists() {
        TransferRequest existingRequest = transferRequest(21L, 1L, 2L, 1000L, "idem-key",
                TransferRequestStatus.COMPLETED);

        when(transferRequestRepository.findByUserIdAndIdempotencyKey(1L, "idem-key"))
                .thenReturn(Optional.of(existingRequest));

        assertThatThrownBy(() -> transferService.transfer(1L, 999L, 2000L, "idem-key"))
                .isInstanceOf(ApiException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.IDEMPOTENCY_KEY_PAYLOAD_MISMATCH);

        verify(userRepository, never()).existsById(any());
        verify(transferExecutionService, never()).execute(any());
        verify(transferPostProcessService, never()).fail(any(), any());
    }

    @Test
    void rejectsAmountExceedingTransferLimitBeforeParticipantValidationWhenNoExistingRequestExists() {
        when(transferRequestRepository.findByUserIdAndIdempotencyKey(1L, "idem-key")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> transferService.transfer(1L, 2L, 100_001L, "idem-key"))
                .isInstanceOf(ApiException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TRANSFER_AMOUNT_LIMIT_EXCEEDED);

        verify(userRepository, never()).existsById(any());
        verify(transferExecutionService, never()).execute(any());
        verify(transferPostProcessService, never()).fail(any(), any());
    }

    @Test
    void rejectsExistingProcessingRequestWithApiConflict() {
        TransferRequest existingRequest = transferRequest(31L, 1L, 2L, 1000L, "idem-key",
                TransferRequestStatus.PROCESSING);

        when(transferRequestRepository.findByUserIdAndIdempotencyKey(1L, "idem-key"))
                .thenReturn(Optional.of(existingRequest));

        assertThatThrownBy(() -> transferService.transfer(1L, 2L, 1000L, "idem-key"))
                .isInstanceOf(ApiException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.REQUEST_ALREADY_PROCESSING);
    }

    @Test
    void returnsCompletedReplayResultFromPersistedTransferHistory() {
        TransferRequest existingRequest = transferRequest(33L, 1L, 2L, 1000L, "idem-key",
                TransferRequestStatus.COMPLETED);
        Transfer completedTransfer = transfer(501L, existingRequest, 1000L,
                LocalDateTime.of(2026, 4, 13, 12, 0), 9000L);

        when(transferRequestRepository.findByUserIdAndIdempotencyKey(1L, "idem-key"))
                .thenReturn(Optional.of(existingRequest));
        when(transferRepository.findByTransferRequestId(33L)).thenReturn(Optional.of(completedTransfer));

        TransferResult result = transferService.transfer(1L, 2L, 1000L, "idem-key");

        assertThat(result.resultType()).isEqualTo(TransferResultType.COMPLETED_REPLAY);
        assertThat(result.transferId()).isEqualTo(501L);
        assertThat(result.receiverUserId()).isEqualTo(2L);
        assertThat(result.amount()).isEqualTo(1000L);
        assertThat(result.transferredAt()).isEqualTo(LocalDateTime.of(2026, 4, 13, 12, 0));
        assertThat(result.balanceAfter()).isEqualTo(9000L);
        verify(transferRepository).findByTransferRequestId(33L);
        verify(transferExecutionService, never()).execute(any());
        verify(transferPostProcessService, never()).complete(any());
    }

    @Test
    void rejectsExistingFailedRequestWithApiConflict() {
        TransferRequest existingRequest = transferRequest(32L, 1L, 2L, 1000L, "idem-key",
                TransferRequestStatus.FAILED);

        when(transferRequestRepository.findByUserIdAndIdempotencyKey(1L, "idem-key"))
                .thenReturn(Optional.of(existingRequest));

        assertThatThrownBy(() -> transferService.transfer(1L, 2L, 1000L, "idem-key"))
                .isInstanceOf(ApiException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.REQUEST_ALREADY_FAILED);
    }

    @Test
    void throwsInternalServerErrorWhenCompletedRequestHasNoPersistedTransferHistory() {
        TransferRequest existingRequest = transferRequest(34L, 1L, 2L, 1000L, "idem-key",
                TransferRequestStatus.COMPLETED);

        when(transferRequestRepository.findByUserIdAndIdempotencyKey(1L, "idem-key"))
                .thenReturn(Optional.of(existingRequest));
        when(transferRepository.findByTransferRequestId(34L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> transferService.transfer(1L, 2L, 1000L, "idem-key"))
                .isInstanceOf(ApiException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INTERNAL_SERVER_ERROR);
    }

    @Test
    void marksTransferRequestAsFailedWhenExecutionThrowsException() {
        User sender = userReference(1L);
        User receiver = userReference(2L);
        ApiException executionException = new ApiException(ErrorCode.INSUFFICIENT_BALANCE);

        when(userRepository.existsById(2L)).thenReturn(true);
        when(transferRequestRepository.findByUserIdAndIdempotencyKey(1L, "idem-key")).thenReturn(Optional.empty());
        when(userRepository.getReferenceById(1L)).thenReturn(sender);
        when(userRepository.getReferenceById(2L)).thenReturn(receiver);
        when(transferRequestRepository.save(any(TransferRequest.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(transferExecutionService.execute(any(TransferRequest.class))).thenThrow(executionException);

        assertThatThrownBy(() -> transferService.transfer(1L, 2L, 1000L, "idem-key"))
                .isSameAs(executionException);

        verify(transferPostProcessService).fail(any(TransferRequest.class),
                org.mockito.ArgumentMatchers.same(executionException));
        verify(transferPostProcessService, never()).complete(any());
    }

    @Test
    @DisplayName("ALL 조회는 송금과 수취 이력을 함께 반환하고 정렬과 hasNext를 반영한다")
    void returnsTransferHistoryForAllDirectionWithSortHasNextAndCounterpartyMapping() {
        // given: 로그인 사용자 기준 SENT/RECEIVED 이력이 함께 존재하고 다음 페이지가 있다.
        Transfer sentTransfer = transfer(200L, 1L, 2L, 1000L,
                LocalDateTime.of(2026, 4, 15, 10, 0), 9000L);
        Transfer receivedTransfer = transfer(199L, 3L, 1L, 500L,
                LocalDateTime.of(2026, 4, 15, 9, 0), 9500L);
        ArgumentCaptor<org.springframework.data.domain.Pageable> pageableCaptor =
                ArgumentCaptor.forClass(org.springframework.data.domain.Pageable.class);

        when(transferRepository.findBySenderWalletUserIdOrReceiverWalletUserId(
                org.mockito.ArgumentMatchers.eq(1L),
                org.mockito.ArgumentMatchers.eq(1L),
                any(org.springframework.data.domain.Pageable.class)
        )).thenReturn(new SliceImpl<>(List.of(sentTransfer, receivedTransfer),
                PageRequest.of(0, 20), true));

        // when: ALL direction으로 송금 이력을 조회한다.
        TransferHistoryResponse response = transferService.getTransferHistory(1L, TransferHistoryDirection.ALL, 0, 20);

        // then: direction, counterpartyUserId, hasNext, 정렬 조건이 올바르게 반영되어야 한다.
        verify(transferRepository).findBySenderWalletUserIdOrReceiverWalletUserId(
                org.mockito.ArgumentMatchers.eq(1L),
                org.mockito.ArgumentMatchers.eq(1L),
                pageableCaptor.capture()
        );
        assertThat(pageableCaptor.getValue()).isEqualTo(PageRequest.of(0, 20,
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))));
        assertThat(response.content()).hasSize(2);
        assertThat(response.content().get(0).direction()).isEqualTo(TransferHistoryDirection.SENT);
        assertThat(response.content().get(0).counterpartyUserId()).isEqualTo(2L);
        assertThat(response.content().get(0).transferredAt()).isEqualTo(LocalDateTime.of(2026, 4, 15, 10, 0));
        assertThat(response.content().get(1).direction()).isEqualTo(TransferHistoryDirection.RECEIVED);
        assertThat(response.content().get(1).counterpartyUserId()).isEqualTo(3L);
        assertThat(response.page()).isEqualTo(0);
        assertThat(response.size()).isEqualTo(20);
        assertThat(response.hasNext()).isTrue();
    }

    @Test
    @DisplayName("SENT 조회는 보낸 송금 이력만 반환한다")
    void returnsTransferHistoryForSentDirectionUsingSentRepositoryPath() {
        // given: 로그인 사용자가 보낸 성공 이력만 존재한다.
        Transfer sentTransfer = transfer(210L, 1L, 2L, 1000L,
                LocalDateTime.of(2026, 4, 15, 10, 0), 9000L);

        when(transferRepository.findBySenderWalletUserId(org.mockito.ArgumentMatchers.eq(1L),
                any(org.springframework.data.domain.Pageable.class)))
                .thenReturn(new SliceImpl<>(List.of(sentTransfer), PageRequest.of(0, 20), false));

        // when: SENT direction으로 송금 이력을 조회한다.
        TransferHistoryResponse response = transferService.getTransferHistory(1L, TransferHistoryDirection.SENT, 0, 20);

        // then: sender 기준 repository 경로를 사용하고 상대 사용자 ID는 receiver user id여야 한다.
        verify(transferRepository).findBySenderWalletUserId(org.mockito.ArgumentMatchers.eq(1L),
                any(org.springframework.data.domain.Pageable.class));
        assertThat(response.content()).singleElement()
                .satisfies(content -> {
                    assertThat(content.direction()).isEqualTo(TransferHistoryDirection.SENT);
                    assertThat(content.counterpartyUserId()).isEqualTo(2L);
                });
        assertThat(response.hasNext()).isFalse();
    }

    @Test
    @DisplayName("RECEIVED 조회는 받은 송금 이력만 반환한다")
    void returnsTransferHistoryForReceivedDirectionUsingReceivedRepositoryPath() {
        // given: 로그인 사용자가 받은 성공 이력만 존재한다.
        Transfer receivedTransfer = transfer(211L, 3L, 1L, 500L,
                LocalDateTime.of(2026, 4, 15, 10, 0), 9500L);

        when(transferRepository.findByReceiverWalletUserId(org.mockito.ArgumentMatchers.eq(1L),
                any(org.springframework.data.domain.Pageable.class)))
                .thenReturn(new SliceImpl<>(List.of(receivedTransfer), PageRequest.of(0, 20), false));

        // when: RECEIVED direction으로 송금 이력을 조회한다.
        TransferHistoryResponse response = transferService.getTransferHistory(1L, TransferHistoryDirection.RECEIVED, 0,
                20);

        // then: receiver 기준 repository 경로를 사용하고 상대 사용자 ID는 sender user id여야 한다.
        verify(transferRepository).findByReceiverWalletUserId(org.mockito.ArgumentMatchers.eq(1L),
                any(org.springframework.data.domain.Pageable.class));
        assertThat(response.content()).singleElement()
                .satisfies(content -> {
                    assertThat(content.direction()).isEqualTo(TransferHistoryDirection.RECEIVED);
                    assertThat(content.counterpartyUserId()).isEqualTo(3L);
                });
        assertThat(response.hasNext()).isFalse();
    }

    @Test
    @DisplayName("조회할 성공 이력이 없으면 빈 목록을 반환한다")
    void returnsEmptyTransferHistoryWhenNoSuccessfulTransferExists() {
        // given: 조회 가능한 성공 이력이 없다.
        when(transferRepository.findBySenderWalletUserIdOrReceiverWalletUserId(
                org.mockito.ArgumentMatchers.eq(1L),
                org.mockito.ArgumentMatchers.eq(1L),
                any(org.springframework.data.domain.Pageable.class)
        )).thenReturn(new SliceImpl<>(List.of(), PageRequest.of(0, 20), false));

        // when: ALL direction으로 송금 이력을 조회한다.
        TransferHistoryResponse response = transferService.getTransferHistory(1L, TransferHistoryDirection.ALL, 0, 20);

        // then: 빈 목록과 hasNext=false로 응답이 조립되어야 한다.
        assertThat(response.content()).isEmpty();
        assertThat(response.page()).isEqualTo(0);
        assertThat(response.size()).isEqualTo(20);
        assertThat(response.hasNext()).isFalse();
    }

    private TransferRequest transferRequest(
            Long requestId,
            Long userId,
            Long receiverUserId,
            Long amount,
            String idempotencyKey,
            TransferRequestStatus status
    ) {
        TransferRequest transferRequest = TransferRequest.create(
                userReference(userId),
                idempotencyKey,
                userReference(receiverUserId),
                amount,
                LocalDateTime.of(2026, 4, 10, 0, 0)
        );
        setField(transferRequest, "id", requestId);
        setField(transferRequest, "status", status);
        return transferRequest;
    }

    private User userReference(Long id) {
        User user = instantiate(User.class);
        setField(user, "id", id);
        return user;
    }

    private Transfer transfer(Long transferId, TransferRequest transferRequest, Long amount, LocalDateTime createdAt,
            Long senderBalanceAfter) {
        Transfer transfer = instantiate(Transfer.class);
        setField(transfer, "id", transferId);
        setField(transfer, "transferRequest", transferRequest);
        setField(transfer, "amount", amount);
        setField(transfer, "senderBalanceAfter", senderBalanceAfter);
        setField(transfer, "createdAt", createdAt);
        return transfer;
    }

    private Transfer transfer(Long transferId, Long senderUserId, Long receiverUserId, Long amount,
            LocalDateTime createdAt, Long senderBalanceAfter) {
        Transfer transfer = instantiate(Transfer.class);
        setField(transfer, "id", transferId);
        setField(transfer, "senderWallet", pointWallet(senderUserId));
        setField(transfer, "receiverWallet", pointWallet(receiverUserId));
        setField(transfer, "amount", amount);
        setField(transfer, "senderBalanceAfter", senderBalanceAfter);
        setField(transfer, "createdAt", createdAt);
        return transfer;
    }

    private PointWallet pointWallet(Long userId) {
        PointWallet pointWallet = instantiate(PointWallet.class);
        setField(pointWallet, "user", userReference(userId));
        return pointWallet;
    }

    private <T> T instantiate(Class<T> type) {
        try {
            java.lang.reflect.Constructor<T> constructor = type.getDeclaredConstructor();
            constructor.setAccessible(true);
            return constructor.newInstance();
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("테스트 객체 생성에 실패했습니다.", exception);
        }
    }

    private void setField(Object target, String fieldName, Object value) {
        try {
            java.lang.reflect.Field field = target.getClass().getDeclaredField(fieldName);
            field.setAccessible(true);
            field.set(target, value);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("테스트 필드 설정에 실패했습니다.", exception);
        }
    }
}
