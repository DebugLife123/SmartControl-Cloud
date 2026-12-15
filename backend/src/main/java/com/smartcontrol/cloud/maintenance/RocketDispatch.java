package com.smartcontrol.cloud.maintenance;

import jakarta.annotation.PreDestroy;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.apache.rocketmq.client.consumer.DefaultMQPushConsumer;
import org.apache.rocketmq.client.consumer.listener.*;
import org.apache.rocketmq.client.producer.*;
import org.apache.rocketmq.common.message.Message;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name="dispatch.enabled",havingValue="true",matchIfMissing=true)
class RocketDispatch {
    private static final String TOPIC="SCC_REPAIR";
    private final DispatchService dispatch;
    private final String address;
    private final io.micrometer.core.instrument.MeterRegistry metrics;
    private DefaultMQProducer producer;
    private DefaultMQPushConsumer consumer;
    RocketDispatch(DispatchService dispatch,@Value("${dispatch.nameserver:127.0.0.1:9876}") String address,io.micrometer.core.instrument.MeterRegistry metrics){this.metrics=metrics;this.dispatch=dispatch;this.address=address;}
    private synchronized void connect() throws Exception {
        if(producer==null){
            var p=new DefaultMQProducer("scc-dispatch-publisher");p.setNamesrvAddr(address);p.setRetryTimesWhenSendFailed(0);p.setVipChannelEnabled(false);
            try { p.start();producer=p; } catch(Exception e){p.shutdown();throw e;}
        }
        if(consumer==null){
            var c=new DefaultMQPushConsumer("scc-repair-consumer");c.setNamesrvAddr(address);c.subscribe(TOPIC,"*");
            c.setConsumeFromWhere(org.apache.rocketmq.common.consumer.ConsumeFromWhere.CONSUME_FROM_FIRST_OFFSET);
            c.setConsumeThreadMin(2);c.setConsumeThreadMax(4);
            c.registerMessageListener((MessageListenerConcurrently)(messages,context)->{
                try {for(var msg:messages) dispatch.consume(UUID.fromString(new String(msg.getBody(),StandardCharsets.UTF_8)));metrics.counter("scc.consumer", "outcome","ok").increment(messages.size());return ConsumeConcurrentlyStatus.CONSUME_SUCCESS;}
                catch(RuntimeException e){metrics.counter("scc.consumer","outcome","retry").increment();return ConsumeConcurrentlyStatus.RECONSUME_LATER;}
            });
            try {c.start();consumer=c;} catch(Exception e){c.shutdown();throw e;}
        }
    }
    @Scheduled(fixedDelayString="${dispatch.poll-ms:1000}") void poll(){
        for(int i=0;i<16 && dispatch.publishOne(event->{
            try {connect();var msg=new Message(TOPIC,"repair",event.toString(),event.toString().getBytes(StandardCharsets.UTF_8));
            if(producer.send(msg,3000).getSendStatus()!=SendStatus.SEND_OK)throw new IllegalStateException("Unconfirmed publication");
            metrics.counter("scc.publish","outcome","ok").increment();}catch(Exception ex){metrics.counter("scc.publish","outcome","retry").increment();throw ex;}
        });i++){ /* bounded batch */ }
    }
    @PreDestroy synchronized void close(){if(consumer!=null)consumer.shutdown();if(producer!=null)producer.shutdown();}
}
