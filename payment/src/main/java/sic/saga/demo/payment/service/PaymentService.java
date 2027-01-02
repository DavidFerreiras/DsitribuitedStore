/*
MIT License

Copyright (c) 2025-2026, Nuno Datia, ISEL

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
*/
package sic.saga.demo.payment.service;

import sic.saga.demo.payment.entity.CreditCard;
import sic.saga.demo.payment.entity.Payment;
import sic.saga.demo.payment.exception.PaymentException;
import sic.saga.demo.payment.repository.CreditCardRepository;
import sic.saga.demo.payment.repository.CustomerRepository;
import sic.saga.demo.payment.repository.PaymentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.Month;
import java.time.OffsetDateTime;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Scanner;

@Service
@Transactional
public class PaymentService {
    private Logger __logger = LoggerFactory.getLogger(getClass());

    @Autowired
    private PaymentRepository paymentRepository;
    @Autowired
    private CreditCardRepository creditCardRepository;
    @Autowired
    private CustomerRepository customerRepository;

    /**
     Helper methods
     * */
    private BigDecimal sumAmount(List<Payment> payments) {
        BigDecimal ret = new BigDecimal(0);
        Month curMonth =  ZonedDateTime.now().getMonth();
        for (Payment p : payments)
        {
            __logger.debug("Payment: {}",p);
            if(p.getCreatedAt().getDayOfMonth()==curMonth.getValue())
                ret.add(p.getAmount());
        }
        __logger.debug("Ammount: {}",ret);
        return ret;
    }

    /*
    * Issue a payment and a refund (places amount negate)
    * This intends to represent an external payment service
    * Requirements:
    *   - The card plafond is equal or higher for current month expenses
    * */
    public Payment createPayment(String creditCard, BigDecimal amount, String issuer, String transaction) {
        CreditCard card = creditCardRepository.findByCardNumber(creditCard);

        if (card == null) {
            throw new PaymentException("Unknown card");
        }

        // payment check
        if (amount.compareTo(BigDecimal.ZERO) > 0) {
            if(!isValidPayment(card, transaction, amount)){
                throw new PaymentException("Credit card exceeded monthly limit");
            }
        }
        // refund check
        if (amount.compareTo(BigDecimal.ZERO) < 0) {
            if(!isValidRefund(transaction, creditCard, amount, issuer)){
                throw new PaymentException("Now a valid transaction to refund");
            }
        }

        Payment payment= new Payment();

        payment.setCreatedAt(OffsetDateTime.now());
        payment.setAmount(amount);
        payment.setIssuer(issuer);
        payment.setCreditCardId(card);
        payment.setTransaction(transaction);

        paymentRepository.saveAndFlush(payment);

        return payment;
    }

    private Boolean isValidPayment(CreditCard creditCard, String transaction, BigDecimal amount) {
        Payment payment = paymentRepository.findByTransaction(transaction);
        if (payment != null) return false;

        BigDecimal total = sumAmount(paymentRepository.findByCreditCard(creditCard)).add(amount);

        return total.compareTo(creditCard.getPlafond()) < 0;
    }

    private Boolean isValidRefund(String transaction, String creditCard, BigDecimal amount, String issuer) {
        List<Payment> payments = paymentRepository.findAllByTransaction(transaction);

        if (payments.size() != 1) return false;

        Payment item = payments.get(0);
        CreditCard card = creditCardRepository.findByCardNumber(creditCard);
        return item.getCreditCardId().equals(card) && item.getIssuer().equals(issuer)
                && item.getAmount().negate().compareTo(amount) == 0;
    }
}
