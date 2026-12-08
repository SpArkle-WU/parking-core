package cn.parkops.agent.agent;

import cn.parkops.agent.domain.AgentInvocation;
import cn.parkops.agent.domain.AgentTypeEnum;
import reactor.core.publisher.Flux;

public interface Agent {
    AgentTypeEnum type();
    String process(AgentInvocation invocation);
    Flux<String> processStream(AgentInvocation invocation);
}
