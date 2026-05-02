package com.jpmc.midascore.component;

import com.jpmc.midascore.entity.UserRecord;
import com.jpmc.midascore.entity.TransactionRecord;
import com.jpmc.midascore.foundation.Transaction;
import com.jpmc.midascore.foundation.Incentive;
import com.jpmc.midascore.repository.UserRepository;
import com.jpmc.midascore.repository.TransactionRecordRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

@Service
public class TransactionListener {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TransactionRecordRepository transactionRecordRepository;

    @Autowired
    private RestTemplate restTemplate;

    @KafkaListener(topics = "${general.kafka-topic}", groupId = "midas-group")
    public void listen(Transaction transaction) {

        // ✅ Fetch users (FIXED Optional)
        UserRecord sender = userRepository.findById(transaction.getSenderId()).orElse(null);
        UserRecord recipient = userRepository.findById(transaction.getRecipientId()).orElse(null);

        // ❌ Validation
        if (sender == null || recipient == null) return;
        if (sender.getBalance() < transaction.getAmount()) return;

        // 🌐 Call Incentive API
        String url = "http://localhost:8080/incentive";

        Incentive response = restTemplate.postForObject(
                url,
                transaction,
                Incentive.class
        );

        float incentiveAmount = (response != null) ? response.getAmount() : 0;

        // 💰 Update balances
        sender.setBalance(sender.getBalance() - transaction.getAmount());

        recipient.setBalance(
                recipient.getBalance() + transaction.getAmount() + incentiveAmount
        );

        userRepository.save(sender);
        userRepository.save(recipient);

        // 📝 Save transaction
        TransactionRecord record = new TransactionRecord(
                sender,
                recipient,
                transaction.getAmount(),
                incentiveAmount
        );

        transactionRecordRepository.save(record);

        // 🧪 DEBUG FINAL ANSWER
        UserRecord wilbur = userRepository.findByName("wilbur").orElse(null);
        if (wilbur != null) {
            System.out.println("WILBUR FINAL: " + (int) wilbur.getBalance());
        }
    }
}