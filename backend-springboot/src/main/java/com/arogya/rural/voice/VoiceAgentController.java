package com.arogya.rural.voice;

import com.arogya.rural.exception.BadRequestException;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.*;

/** These exact routes use service AND expiring call-token authorization instead of user JWTs. */
@RestController @RequestMapping("/api/voice-agent") @RequiredArgsConstructor
public class VoiceAgentController {
    private final VoiceConversationService service;
    @PostMapping("/{operation:connect|turn|tool|close|metric}")
    public Object execute(@PathVariable String operation,@RequestHeader(value="X-Voice-Agent-Secret",required=false) String secret,
                          @RequestHeader(value="X-Voice-Session",required=false) String token,@RequestBody Map<String,Object> body) {
        service.authenticateService(secret);
        Set<String> fields=switch(operation) {case "metric" -> Set.of("callSid","turn","latencyMs");case "turn" -> Set.of("callSid","turn");case "tool" -> Set.of("callSid","turn","name","arguments");default -> Set.of("callSid");};
        if(!fields.equals(body.keySet()) || !(body.get("callSid") instanceof String sid) || sid.length()>64) throw new BadRequestException("Invalid agent request");
        return switch(operation) {
            case "metric" -> {
                if(!(body.get("latencyMs") instanceof Number n) || n.doubleValue()!=n.intValue()) throw new BadRequestException("Invalid latency");
                yield service.measure(token,sid,turn(body.get("turn")),n.intValue());
            }
            case "connect" -> service.connect(token,sid);
            case "close" -> {service.close(token,sid);yield Map.of("status","CLOSED");}
            case "turn" -> service.advance(token,sid,turn(body.get("turn")));
            case "tool" -> {
                if(!(body.get("name") instanceof String name) || !(body.get("arguments") instanceof Map<?,?> args) || args.size()>2) throw new BadRequestException("Invalid tool request");
                Map<String,Object> arguments=new HashMap<>();args.forEach((k,v)->arguments.put(String.valueOf(k),v));
                yield service.tool(token,sid,turn(body.get("turn")),name,arguments);
            }
            default -> throw new BadRequestException("Unsupported operation");
        };
    }
    private static int turn(Object value) {if(!(value instanceof Number n) || n.doubleValue()!=n.intValue() || n.intValue()<1 || n.intValue()>40) throw new BadRequestException("Invalid turn");return n.intValue();}
}
