#!/usr/bin/env python3
"""
ANDROGENT (NOVA) — Real QLoRA Fine-Tuning Pipeline for Qwen3-1.7B.
NOTE: Requires GPU hardware (e.g. NVIDIA T4 / A10 / RTX 4090) with PyTorch, transformers, peft, trl, bitsandbytes.
This script has NOT been executed against GPU weights on the headless build VM.
"""
import argparse
import json
from pathlib import Path


def parse_args():
    p = argparse.ArgumentParser(description="Fine-tune Qwen3-1.7B with QLoRA on ANDROGENT tool-calling data")
    p.add_argument("--base-model", default="Qwen/Qwen3-1.7B")
    p.add_argument("--dataset", default="ml/datasets/androgent_tool_calling_seed.jsonl")
    p.add_argument("--output-dir", default="ml/outputs/androgent-qwen3-1.7b-lora")
    p.add_argument("--epochs", type=int, default=3)
    p.add_argument("--lr", type=float, default=2e-4)
    p.add_argument("--lora-r", type=int, default=16)
    p.add_argument("--lora-alpha", type=int, default=32)
    p.add_argument("--max-seq-len", type=int, default=1024)
    p.add_argument("--dry-run", action="store_true", help="Validate dataset without loading GPU model")
    return p.parse_args()


def load_jsonl(path: Path):
    rows = []
    with path.open("r", encoding="utf-8") as f:
        for line in f:
            line = line.strip()
            if line:
                rows.append(json.loads(line))
    return rows


def main():
    args = parse_args()
    rows = load_jsonl(Path(args.dataset))
    print(f"[ANDROGENT] Loaded {len(rows)} training examples from {args.dataset}")
    if args.dry_run:
        print("[ANDROGENT] Dry-run complete. All JSONL rows parsed successfully.")
        return

    import torch
    from datasets import Dataset
    from peft import LoraConfig, get_peft_model
    from transformers import AutoModelForCausalLM, AutoTokenizer, BitsAndBytesConfig, TrainingArguments
    from trl import SFTTrainer

    tokenizer = AutoTokenizer.from_pretrained(args.base_model, trust_remote_code=False)
    if tokenizer.pad_token is None:
        tokenizer.pad_token = tokenizer.eos_token

    bnb_config = BitsAndBytesConfig(
        load_in_4bit=True,
        bnb_4bit_quant_type="nf4",
        bnb_4bit_compute_dtype=torch.bfloat16 if torch.cuda.is_bf16_supported() else torch.float16,
        bnb_4bit_use_double_quant=True,
    )
    model = AutoModelForCausalLM.from_pretrained(
        args.base_model,
        quantization_config=bnb_config,
        device_map="auto",
    )

    lora_config = LoraConfig(
        r=args.lora_r,
        lora_alpha=args.lora_alpha,
        target_modules=["q_proj", "k_proj", "v_proj", "o_proj", "gate_proj", "up_proj", "down_proj"],
        lora_dropout=0.05,
        bias="none",
        task_type="CAUSAL_LM",
    )
    model = get_peft_model(model, lora_config)
    model.print_trainable_parameters()

    def format_row(example):
        return {"text": tokenizer.apply_chat_template(example["messages"], tokenize=False)}

    ds = Dataset.from_list([format_row(r) for r in rows])

    train_args = TrainingArguments(
        output_dir=args.output_dir,
        num_train_epochs=args.epochs,
        per_device_train_batch_size=2,
        gradient_accumulation_steps=4,
        learning_rate=args.lr,
        lr_scheduler_type="cosine",
        warmup_ratio=0.05,
        logging_steps=10,
        save_strategy="epoch",
        fp16=not torch.cuda.is_bf16_supported(),
        bf16=torch.cuda.is_bf16_supported(),
        report_to="none",
    )

    trainer = SFTTrainer(
        model=model,
        tokenizer=tokenizer,
        train_dataset=ds,
        dataset_text_field="text",
        max_seq_length=args.max_seq_len,
        args=train_args,
    )
    trainer.train()
    model.save_pretrained(args.output_dir)
    tokenizer.save_pretrained(args.output_dir)
    print(f"[ANDROGENT] Saved LoRA adapter to {args.output_dir}")


if __name__ == "__main__":
    main()
