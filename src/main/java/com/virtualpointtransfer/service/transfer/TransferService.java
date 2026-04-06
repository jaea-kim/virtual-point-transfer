package com.virtualpointtransfer.service.transfer;

import org.springframework.stereotype.Service;

@Service
public class TransferService {

    //TODO: 송금 비지니스 로직 구현
    public TransferResult transfer(Long senderUserId, Long receiverUserId, Long amount, String idempotencyKey
    ) {
        throw new UnsupportedOperationException("현재 단계에서는 송금 비즈니스 로직이 아직 구현되지 않았습니다.");
    }
}
